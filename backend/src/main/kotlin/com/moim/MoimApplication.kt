package com.moim

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication
import java.net.URI
import java.net.URLDecoder
import java.time.LocalDateTime
import java.time.ZoneId

@SpringBootApplication
@ConfigurationPropertiesScan
class MoimApplication

/** 모임 일정과 자동 종료 시각은 한국 시간 기준으로 다룬다. */
val KST: ZoneId = ZoneId.of("Asia/Seoul")
fun nowKst(): LocalDateTime = LocalDateTime.now(KST)

fun main(args: Array<String>) {
    applyDatabaseUrl(System.getenv("DATABASE_URL"))
    runApplication<MoimApplication>(*args)
}

/**
 * Neon·Supabase 등이 주는 `postgresql://사용자:비밀번호@호스트/DB?sslmode=require` 주소를
 * Spring이 쓰는 JDBC 설정(url, username, password)으로 바꿔 넣는다.
 */
internal fun applyDatabaseUrl(raw: String?) {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return
    if (value.startsWith("jdbc:")) {
        System.setProperty("spring.datasource.url", value)
        return
    }
    val uri = URI(value)
    require(uri.scheme == "postgres" || uri.scheme == "postgresql") { "DATABASE_URL은 postgresql:// 로 시작해야 합니다." }
    val port = if (uri.port > 0) ":${uri.port}" else ""
    val query = uri.rawQuery?.let { "?$it" } ?: ""
    System.setProperty("spring.datasource.url", "jdbc:postgresql://${uri.host}$port${uri.rawPath}$query")
    uri.rawUserInfo?.split(":", limit = 2)?.let { parts ->
        System.setProperty("spring.datasource.username", URLDecoder.decode(parts[0], Charsets.UTF_8))
        if (parts.size > 1) System.setProperty("spring.datasource.password", URLDecoder.decode(parts[1], Charsets.UTF_8))
    }
}
