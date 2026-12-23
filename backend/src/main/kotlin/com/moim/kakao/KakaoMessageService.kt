package com.moim.kakao

import com.moim.auth.KakaoApiException
import com.moim.auth.KakaoClient
import com.moim.auth.KakaoTokens
import com.moim.common.BadRequestException
import com.moim.common.ConflictException
import com.moim.common.NotFoundException
import com.moim.config.MoimProperties
import com.moim.user.UserDto
import com.moim.user.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Instant
import java.util.concurrent.Executors

/** available: 서버에서 이 기능을 켰는지, expired: 다시 연결해야 보낼 수 있는지. */
data class KakaoMessageStatus(val available: Boolean, val on: Boolean, val expired: Boolean, val lastError: String?, val lastSentAt: Instant?, val lastSentCount: Int?)

/**
 * 공지·태그 알림을 카카오톡 메시지로 보낸다. 카카오 규칙상 서비스가 아니라 **글쓴이가 카톡 친구에게** 보내는 1:1 메시지다.
 * 그래서 글쓴이와 받는 사람이 카톡 친구이고, 둘 다 이 알림을 켜서 동의했을 때만 간다. 나머지는 휴대폰 알림·앱 안 알림으로 받는다.
 */
@Service
class KakaoMessageService(
    private val links: KakaoMessageLinkRepository,
    private val users: UserRepository,
    private val kakao: KakaoClient,
    private val properties: MoimProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "kakao-message").apply { isDaemon = true } }

    private val available get() = properties.kakao.messageAvailable

    fun status(userId: Long): KakaoMessageStatus {
        val link = links.findById(userId).orElse(null)
        return KakaoMessageStatus(available, link != null, link?.expired == true, link?.lastError, link?.lastSentAt, link?.lastSentCount)
    }

    fun consentUrl(redirectUri: String): String {
        checkAvailable()
        return kakao.authorizeUrl(redirectUri, SCOPES.joinToString(","))
    }

    fun turnOn(userId: Long, code: String, redirectUri: String): KakaoMessageStatus {
        checkAvailable()
        val user = users.findById(userId).orElseThrow { NotFoundException("사용자를 찾을 수 없어요.") }
        if (user.kakaoId == null) throw BadRequestException("카카오를 먼저 연결해 주세요.")
        val (tokens, profile) = kakao.authorize(code, redirectUri)
        if (profile.id != user.kakaoId) throw ConflictException("Gruping에 연결한 카카오 계정과 달라요. 같은 계정으로 동의해 주세요.")
        if (!tokens.scopes.containsAll(SCOPES)) throw BadRequestException("친구 목록과 메시지 전송에 모두 동의해야 켤 수 있어요.")
        links.save(KakaoMessageLink(userId, tokens.accessToken, expiry(tokens), tokens.refreshToken))
        return status(userId)
    }

    fun turnOff(userId: Long) = links.deleteById(userId)

    /** 지금 내가 카카오톡 메시지를 보낼 수 있는 사람들(카톡 친구이면서 이 알림을 켠 사람). */
    fun reachableFriends(userId: Long): List<UserDto> {
        checkAvailable()
        val link = links.findById(userId).orElse(null) ?: throw BadRequestException("카카오톡 메시지를 먼저 켜 주세요.")
        val friendIds = try {
            withToken(link) { kakao.friends(it) }.map { it.id }.toSet()
        } catch (e: KakaoApiException) {
            log.warn("카카오 친구 목록 실패 {} {}: {}", e.status, e.code, e.message)
            throw BadRequestException(explain(e.code))
        }
        val on = links.findAll().map { it.userId }.toSet() - userId
        return users.findAllById(on).filter { it.kakaoId in friendIds }.map { UserDto.of(it) }
    }

    /** [senderId]가 쓴 공지·태그를 [receiverIds]에게 보낸다. 글 저장이 끝난 뒤 따로 보내서 저장을 늦추지 않는다. */
    fun send(senderId: Long, receiverIds: Collection<Long>, title: String, text: String, path: String) {
        if (!available || receiverIds.isEmpty()) return
        val ids = receiverIds.toSet() - senderId
        val task = Runnable {
            executor.execute {
                runCatching { deliver(senderId, ids, title, text, path) }.onFailure { log.warn("카카오톡 메시지 오류: {}", it.message) }
            }
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                override fun afterCommit() = task.run()
            })
        } else {
            task.run()
        }
    }

    /** [friendId]에게 시험 카톡을 보낸다. 실패하면 카카오가 알려 준 이유를 오류로 돌려준다. */
    fun sendTest(userId: Long, friendId: Long): KakaoMessageStatus {
        if (reachableFriends(userId).none { it.id == friendId }) throw BadRequestException("지금 카톡을 보낼 수 없는 친구예요.")
        deliver(userId, setOf(friendId), "Gruping", "시험 카톡이에요. 이 메시지가 보이면 공지와 태그도 카톡으로 받을 수 있어요.", "/notifications")
        return status(userId).also { s -> s.lastError?.let { throw BadRequestException(it) } }
    }

    private fun deliver(senderId: Long, receiverIds: Set<Long>, title: String, text: String, path: String) {
        val link = links.findById(senderId).orElse(null)?.takeIf { !it.expired } ?: return
        val body = "[$title]\n$text".let { if (it.length > MAX_TEXT) it.take(MAX_TEXT - 1) + "…" else it }
        val url = properties.siteUrl.trimEnd('/') + path
        var sent = 0
        val error = try {
            val on = links.findAllById(receiverIds).map { it.userId }
            val kakaoIds = users.findAllById(on).mapNotNull { it.kakaoId }.toSet()
            val uuids = if (kakaoIds.isEmpty()) emptyList() else withToken(link) { kakao.friends(it) }.filter { it.id in kakaoIds }.map { it.uuid }
            var problem = when {
                kakaoIds.isEmpty() -> NOBODY_ON
                uuids.isEmpty() -> NO_FRIENDS
                else -> null
            }
            for (chunk in uuids.chunked(KakaoClient.MAX_RECEIVERS)) {
                // 한 묶음이 실패해도(상대가 메시지를 막은 경우 등) 나머지는 보낸다.
                try {
                    val result = withToken(link) { kakao.sendText(it, chunk, body, url) }
                    sent += result.sent
                    if (result.sent < chunk.size) problem = explain(result.failures.firstOrNull())
                } catch (e: KakaoApiException) {
                    log.warn("카카오톡 메시지 실패 {} {}: {}", e.status, e.code, e.message)
                    problem = explain(e.code)
                    if (link.expired) break
                }
            }
            problem
        } catch (e: KakaoApiException) {
            log.warn("카카오 친구 목록 실패 {} {}: {}", e.status, e.code, e.message)
            explain(e.code)
        } catch (e: RuntimeException) {
            log.warn("카카오톡 메시지 오류", e)
            explain(null)
        }
        log.info("카카오톡 메시지: 대상 {}명, 전송 {}명, 결과 {}", receiverIds.size, sent, error ?: "정상")
        remember(link) {
            it.lastError = error
            if (sent > 0) {
                it.lastSentAt = Instant.now()
                it.lastSentCount = sent
            }
        }
    }

    /** 액세스 토큰이 만료됐으면 갱신해서 [block]을 실행한다. 갱신도 안 되면 다시 연결이 필요한 상태로 표시한다. */
    private fun <T> withToken(link: KakaoMessageLink, block: (String) -> T): T {
        if (link.accessExpiresAt.isBefore(Instant.now().plusSeconds(60))) refresh(link)
        return try {
            block(link.accessToken)
        } catch (e: KakaoApiException) {
            if (e.code == NO_CONSENT) markExpired(link)
            if (e.status != 401) throw e
            refresh(link)
            block(link.accessToken)
        }
    }

    private fun refresh(link: KakaoMessageLink) {
        val tokens = try {
            kakao.refresh(link.refreshToken ?: throw KakaoApiException(400, null, "리프레시 토큰 없음"))
        } catch (e: KakaoApiException) {
            // 연결 실패나 카카오 쪽 장애는 다음에 다시 시도한다. 거절(400·401)일 때만 다시 연결을 받는다.
            if (e.status == 400 || e.status == 401) markExpired(link)
            throw e
        }
        val apply: (KakaoMessageLink) -> Unit = { l ->
            l.accessToken = tokens.accessToken
            l.accessExpiresAt = expiry(tokens)
            tokens.refreshToken?.let { l.refreshToken = it }
        }
        apply(link)
        remember(link, apply)
    }

    private fun markExpired(link: KakaoMessageLink) {
        link.expired = true
        remember(link) { it.expired = true }
    }

    /** 보내는 사이에 알림을 껐다면 되살리지 않도록, 아직 있을 때만 고친다. */
    private fun remember(link: KakaoMessageLink, change: (KakaoMessageLink) -> Unit) {
        val saved = links.findById(link.userId).orElse(null)?.takeIf { it.createdAt == link.createdAt } ?: return
        change(saved)
        links.save(saved)
    }

    private fun checkAvailable() {
        if (!available) throw BadRequestException("카카오톡 메시지 알림은 아직 준비 중이에요.")
    }

    private fun expiry(tokens: KakaoTokens): Instant = Instant.now().plusSeconds(tokens.expiresIn)

    companion object {
        val SCOPES = listOf("friends", "talk_message")
        private const val MAX_TEXT = 200
        private const val NOBODY_ON = "받는 사람 중에 카카오톡 메시지를 켠 사람이 없어서 보내지 않았어요."
        private const val NO_FRIENDS = "받는 사람이 내 카톡 친구 목록에서 확인되지 않아 보내지 못했어요. 서로 카톡 친구인지, 앱 멤버 초대를 수락했는지 확인해 주세요."

        /** 사용자가 카카오에서 동의를 철회했을 때의 오류 코드. */
        private const val NO_CONSENT = -402

        fun explain(code: Int?): String = when (code) {
            -3, -5 -> "아직 카카오 심사 전이라 앱 멤버로 등록된 사람끼리만 보낼 수 있어요."
            NO_CONSENT -> "카카오 동의가 풀렸어요. 다시 연결해 주세요."
            -10, -532 -> "오늘 보낼 수 있는 카카오톡 메시지를 다 썼어요. 내일 다시 보낼 수 있어요."
            -533, -536 -> "받는 사람이 오늘 받을 수 있는 카카오톡 메시지가 꽉 찼어요."
            -530 -> "받는 사람이 카카오톡 메시지를 받지 않도록 해 뒀어요."
            else -> "카카오톡 메시지를 보내지 못했어요. (카카오 코드 ${code ?: "없음"})"
        }
    }
}
