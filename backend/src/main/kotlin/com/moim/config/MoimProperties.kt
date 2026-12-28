package com.moim.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "moim")
data class MoimProperties(
    /** 화면 주소. 카카오톡 메시지의 버튼이 이 주소로 열린다. */
    val siteUrl: String = "https://gruping-iota.vercel.app",
    val uploadDir: String = "./uploads",
    val imageStore: String = "file",
    val corsOrigins: List<String> = listOf("http://localhost:5173"),
    /** 서비스 관리자의 계정 번호(users.id)들. 숫자가 아닌 값은 무시한다. */
    val adminUserIds: List<String> = emptyList(),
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
        /** 카카오톡 메시지 알림. 카카오 콘솔에서 동의항목(친구 목록, 메시지 전송)을 켠 뒤에 true로 바꾼다. */
        val messageEnabled: Boolean = false,
        val authUrl: String = "https://kauth.kakao.com",
        val apiUrl: String = "https://kapi.kakao.com",
    ) {
        val enabled: Boolean get() = restApiKey.isNotBlank()
        val messageAvailable: Boolean get() = enabled && messageEnabled
    }
}
