package com.moim

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication
import java.time.LocalDateTime
import java.time.ZoneId

@SpringBootApplication
@ConfigurationPropertiesScan
class MoimApplication

/** 모임 일정과 자동 종료 시각은 한국 시간 기준으로 다룬다. */
val KST: ZoneId = ZoneId.of("Asia/Seoul")
fun nowKst(): LocalDateTime = LocalDateTime.now(KST)

fun main(args: Array<String>) {
    runApplication<MoimApplication>(*args)
}
