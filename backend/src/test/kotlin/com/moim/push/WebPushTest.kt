package com.moim.push

import org.junit.jupiter.api.Test
import java.security.interfaces.ECPublicKey
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.ECPublicKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WebPushTest {
    private fun hmac(key: ByteArray, data: ByteArray) = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(key, "HmacSHA256")); doFinal(data) }

    /** 받는 쪽(브라우저)이 하는 복호화를 그대로 따라 해서 내용이 되살아나는지 본다. */
    @Test
    fun encryptRoundTrip() {
        val ua = WebPush.newKeyPair()
        val uaPublic = WebPush.rawPublic(ua.public as ECPublicKey)
        val auth = ByteArray(16) { it.toByte() }
        val message = """{"title":"모임","body":"새 공지: 토요일 모임"}""".toByteArray()
        val out = WebPush.encrypt(message, uaPublic, auth)

        val salt = out.copyOfRange(0, 16)
        val idLen = out[20].toInt()
        val asPublic = out.copyOfRange(21, 21 + idLen)
        val secret = KeyAgreement.getInstance("ECDH").run { init(ua.private); doPhase(WebPush.publicKey(asPublic), true); generateSecret() }
        val ikm = hmac(hmac(auth, secret), "WebPush: info".toByteArray() + byteArrayOf(0) + uaPublic + asPublic + byteArrayOf(1))
        val prk = hmac(salt, ikm)
        val cek = hmac(prk, "Content-Encoding: aes128gcm".toByteArray() + byteArrayOf(0, 1)).copyOf(16)
        val nonce = hmac(prk, "Content-Encoding: nonce".toByteArray() + byteArrayOf(0, 1)).copyOf(12)
        val plain = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(cek, "AES"), GCMParameterSpec(128, nonce))
            doFinal(out.copyOfRange(21 + idLen, out.size))
        }
        assertEquals(2, plain.last().toInt())
        assertEquals(String(message), String(plain.copyOf(plain.size - 1)))
    }

    @Test
    fun vapidSignatureVerifies() {
        val pair = WebPush.newKeyPair()
        val pub = WebPush.rawPublic(pair.public as ECPublicKey)
        val header = WebPush.vapidHeader("https://fcm.googleapis.com/fcm/send/abc", "https://example.com", pub, pair.private as java.security.interfaces.ECPrivateKey)
        val token = header.substringAfter("t=").substringBefore(",")
        val (h, c, s) = token.split(".")
        assertTrue(String(WebPush.unb64(c)).contains("\"aud\":\"https://fcm.googleapis.com\""))
        val ok = Signature.getInstance("SHA256withECDSAinP1363Format").run {
            initVerify(WebPush.publicKey(pub)); update("$h.$c".toByteArray()); verify(WebPush.unb64(s))
        }
        assertTrue(ok)
        assertEquals(WebPush.b64(pub), header.substringAfter("k="))
    }
}
