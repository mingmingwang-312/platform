package com.moim.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "moim")
data class MoimProperties(
    val uploadDir: String = "./uploads",
    val imageStore: String = "file",
    val corsOrigins: List<String> = listOf("http://localhost:5173"),
    val kakao: Kakao = Kakao(),
    val push: Push = Push(),
) {
    /** 휴대폰 알림(웹 푸시). 키를 비워 두면 서버가 처음 실행될 때 만들어 DB에 저장한다. */
    data class Push(
        val subject: String = "https://gruping-iota.vercel.app",
        val vapidPublicKey: String = "",
        val vapidPrivateKey: String = "",
    )

    data class Kakao(
        val restApiKey: String = "",
        val clientSecret: String = "",
    ) {
        val enabled: Boolean get() = restApiKey.isNotBlank()
    }
}
