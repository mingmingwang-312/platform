package com.snapfeed.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "snapfeed")
data class SnapfeedProperties(
    val uploadDir: String = "./uploads",
    val corsOrigins: List<String> = listOf("http://localhost:5173"),
)
