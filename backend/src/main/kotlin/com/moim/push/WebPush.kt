package com.moim.push

import java.math.BigInteger
import java.net.URI
import java.nio.ByteBuffer
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPrivateKeySpec
import java.security.spec.ECPublicKeySpec
import java.time.Instant
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 웹 푸시(RFC 8291 aes128gcm 암호화 + RFC 8292 VAPID)를 JDK 기본 기능만으로 처리한다.
 * 외부 유료 서비스 없이 브라우저 회사(구글·애플·모질라)의 무료 푸시 서버로 바로 보낸다.
 */
object WebPush {
    private val random = SecureRandom()
    private val b64 = Base64.getUrlEncoder().withoutPadding()
    private val params: ECParameterSpec = AlgorithmParameters.getInstance("EC").run {
        init(ECGenParameterSpec("secp256r1"))
        getParameterSpec(ECParameterSpec::class.java)
    }

    fun b64(bytes: ByteArray): String = b64.encodeToString(bytes)
    fun unb64(text: String): ByteArray = Base64.getUrlDecoder().decode(text.trim().trimEnd('=').replace('+', '-').replace('/', '_'))

    fun newKeyPair(): KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1"), random) }.generateKeyPair()

    /** 공개키를 65바이트(0x04 || x || y) 형태로. 브라우저 applicationServerKey와 같은 형식이다. */
    fun rawPublic(key: ECPublicKey): ByteArray =
        byteArrayOf(4) + unsigned32(key.w.affineX) + unsigned32(key.w.affineY)

    fun rawPrivate(key: ECPrivateKey): ByteArray = unsigned32(key.s)

    fun publicKey(raw: ByteArray): ECPublicKey {
        require(raw.size == 65 && raw[0] == 4.toByte()) { "공개키 형식이 올바르지 않습니다." }
        val point = ECPoint(BigInteger(1, raw.copyOfRange(1, 33)), BigInteger(1, raw.copyOfRange(33, 65)))
        return KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(point, params)) as ECPublicKey
    }

    fun privateKey(raw: ByteArray): ECPrivateKey =
        KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(BigInteger(1, raw), params)) as ECPrivateKey

    /** 받는 기기의 p256dh·auth 키로 내용을 암호화한 요청 본문(aes128gcm). */
    fun encrypt(payload: ByteArray, p256dh: ByteArray, auth: ByteArray, salt: ByteArray = ByteArray(16).also(random::nextBytes), local: KeyPair = newKeyPair()): ByteArray {
        val uaPublic = publicKey(p256dh)
        val asPublic = rawPublic(local.public as ECPublicKey)
        val secret = KeyAgreement.getInstance("ECDH").run {
            init(local.private)
            doPhase(uaPublic, true)
            generateSecret()
        }
        val prkKey = hmac(auth, secret)
        val ikm = hmac(prkKey, "WebPush: info".toByteArray() + ZERO + p256dh + asPublic + ONE)
        val prk = hmac(salt, ikm)
        val cek = hmac(prk, "Content-Encoding: aes128gcm".toByteArray() + ZERO + ONE).copyOf(16)
        val nonce = hmac(prk, "Content-Encoding: nonce".toByteArray() + ZERO + ONE).copyOf(12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(cek, "AES"), GCMParameterSpec(128, nonce))
        }
        val body = cipher.doFinal(payload + byteArrayOf(2)) // 0x02 = 마지막 레코드 표시
        val header = ByteBuffer.allocate(16 + 4 + 1 + asPublic.size)
            .put(salt).putInt(4096).put(asPublic.size.toByte()).put(asPublic).array()
        return header + body
    }

    /** VAPID Authorization 헤더 값. */
    fun vapidHeader(endpoint: String, subject: String, publicKey: ByteArray, privateKey: ECPrivateKey, now: Instant = Instant.now()): String {
        val uri = URI(endpoint)
        val audience = "${uri.scheme}://${uri.host}${if (uri.port > 0) ":${uri.port}" else ""}"
        val header = b64("""{"typ":"JWT","alg":"ES256"}""".toByteArray())
        val exp = now.plusSeconds(12 * 3600).epochSecond
        val claims = b64("""{"aud":"$audience","exp":$exp,"sub":"${subject.replace("\"", "")}"}""".toByteArray())
        val signingInput = "$header.$claims"
        val signature = Signature.getInstance("SHA256withECDSAinP1363Format").run {
            initSign(privateKey)
            update(signingInput.toByteArray())
            sign()
        }
        return "vapid t=$signingInput.${b64(signature)}, k=${b64(publicKey)}"
    }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(key, "HmacSHA256")); doFinal(data) }

    private val ZERO = byteArrayOf(0)
    private val ONE = byteArrayOf(1)

    private fun unsigned32(n: BigInteger): ByteArray {
        val bytes = n.toByteArray()
        return when {
            bytes.size == 32 -> bytes
            bytes.size > 32 -> bytes.copyOfRange(bytes.size - 32, bytes.size)
            else -> ByteArray(32 - bytes.size) + bytes
        }
    }
}
