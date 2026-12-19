package com.moim.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "moim")
data class MoimProperties(
    val uploadDir: String = "./uploads",
    val imageStore: String = "file",
    val corsOrigins: List<String> = listOf("http://localhost:5173"),
    val kakao: Kakao = Kakao(),
) {
    data class Kakao(
        val restApiKey: String = "",
        val clientSecret: String = "",
    ) {
        val enabled: Boolean get() = restApiKey.isNotBlank()
    }
}
