package com.moim.push

import com.moim.common.BadRequestException
import com.moim.config.MoimProperties
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.time.Duration
import java.util.concurrent.Executors

data class PushKeys(val p256dh: String, val auth: String)
data class SubscribeRequest(val endpoint: String, val keys: PushKeys)
data class UnsubscribeRequest(val endpoint: String)
data class PushKeyResponse(val publicKey: String)

/** 휴대폰 알림 내용. url은 알림을 눌렀을 때 열 화면. */
data class PushMessage(val title: String, val body: String, val url: String, val tag: String? = null)

@Service
class PushService(
    private val subscriptions: PushSubscriptionRepository,
    private val settings: AppSettingRepository,
    private val properties: MoimProperties,
    private val objectMapper: ObjectMapper,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "web-push").apply { isDaemon = true } }
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()

    private class Vapid(val publicRaw: ByteArray, val privateKey: ECPrivateKey)

    @Volatile private var vapid: Vapid? = null

    /** 환경변수(VAPID_PUBLIC_KEY·VAPID_PRIVATE_KEY)가 있으면 그것을, 없으면 DB에 저장해 둔 키를(없으면 새로 만들어) 쓴다. */
    private fun vapid(): Vapid = vapid ?: synchronized(this) {
        vapid ?: loadVapid().also { vapid = it }
    }

    private fun loadVapid(): Vapid {
        val cfg = properties.push
        if (cfg.vapidPublicKey.isNotBlank() && cfg.vapidPrivateKey.isNotBlank()) {
            return Vapid(WebPush.unb64(cfg.vapidPublicKey), WebPush.privateKey(WebPush.unb64(cfg.vapidPrivateKey)))
        }
        val pub = settings.findById(PUBLIC).orElse(null)?.value
        val priv = settings.findById(PRIVATE).orElse(null)?.value
        if (pub != null && priv != null) return Vapid(WebPush.unb64(pub), WebPush.privateKey(WebPush.unb64(priv)))
        val pair = WebPush.newKeyPair()
        val pubRaw = WebPush.rawPublic(pair.public as ECPublicKey)
        settings.save(AppSetting(PUBLIC, WebPush.b64(pubRaw)))
        settings.save(AppSetting(PRIVATE, WebPush.b64(WebPush.rawPrivate(pair.private as ECPrivateKey))))
        return Vapid(pubRaw, pair.private as ECPrivateKey)
    }

    fun publicKey() = PushKeyResponse(WebPush.b64(vapid().publicRaw))

    @Transactional
    fun subscribe(userId: Long, req: SubscribeRequest) {
        val endpoint = req.endpoint.trim()
        if (!endpoint.startsWith("https://") || endpoint.length > 1000) throw BadRequestException("알림 주소가 올바르지 않아요.")
        runCatching {
            WebPush.publicKey(WebPush.unb64(req.keys.p256dh))
            require(WebPush.unb64(req.keys.auth).size == 16)
        }.onFailure { throw BadRequestException("알림 키가 올바르지 않아요.") }
        val existing = subscriptions.findByEndpoint(endpoint)
        if (existing != null) {
            existing.userId = userId
            existing.p256dh = req.keys.p256dh
            existing.auth = req.keys.auth
        } else {
            subscriptions.save(PushSubscription(userId, endpoint, req.keys.p256dh, req.keys.auth))
        }
    }

    @Transactional
    fun unsubscribe(userId: Long, endpoint: String) {
        subscriptions.findByEndpoint(endpoint.trim())?.takeIf { it.userId == userId }?.let(subscriptions::delete)
    }

    /** 휴대폰 알림을 보낸다. DB 저장이 끝난 뒤에 따로 보내서 글 저장을 늦추지 않는다. */
    fun send(userIds: Collection<Long>, message: PushMessage) {
        if (userIds.isEmpty()) return
        val ids = userIds.toSet()
        val task = Runnable { executor.execute { deliver(ids, message) } }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                override fun afterCommit() = task.run()
            })
        } else {
            task.run()
        }
    }

    private fun deliver(userIds: Set<Long>, message: PushMessage) {
        val targets = runCatching { subscriptions.findAllByUserIdIn(userIds) }.getOrElse {
            log.warn("푸시 대상 조회 실패: {}", it.message)
            return
        }
        if (targets.isEmpty()) return
        val payload = objectMapper.writeValueAsBytes(
            mapOf("title" to message.title.take(60), "body" to message.body.take(200), "url" to message.url, "tag" to message.tag),
        )
        val keys = vapid()
        targets.forEach { sub ->
            runCatching {
                val body = WebPush.encrypt(payload, WebPush.unb64(sub.p256dh), WebPush.unb64(sub.auth))
                val request = HttpRequest.newBuilder(URI(sub.endpoint))
                    .timeout(Duration.ofSeconds(15))
                    .header("TTL", "86400")
                    .header("Urgency", "high")
                    .header("Content-Type", "application/octet-stream")
                    .header("Content-Encoding", "aes128gcm")
                    .header("Authorization", WebPush.vapidHeader(sub.endpoint, properties.push.subject, keys.publicRaw, keys.privateKey))
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build()
                val res = http.send(request, HttpResponse.BodyHandlers.ofString())
                when {
                    // 404·410: 앱을 지웠거나 알림을 끈 기기. 구독을 정리한다.
                    res.statusCode() == 404 || res.statusCode() == 410 -> subscriptions.delete(sub)
                    res.statusCode() >= 400 -> log.warn("푸시 실패 {} {}: {}", res.statusCode(), URI(sub.endpoint).host, res.body().take(200))
                }
            }.onFailure { log.warn("푸시 전송 오류 {}: {}", runCatching { URI(sub.endpoint).host }.getOrNull(), it.message) }
        }
    }

    companion object {
        private const val PUBLIC = "vapid.public"
        private const val PRIVATE = "vapid.private"
    }
}
