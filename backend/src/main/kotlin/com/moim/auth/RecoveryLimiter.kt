package com.moim.auth

import com.moim.common.ApiException
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/** 복구 코드를 마구 넣어 보는 것을 막는다: 한 곳에서 틀린 코드를 여러 번 넣으면 잠시 막는다. */
@Component
class RecoveryLimiter {
    private class Window(var start: Instant, var failures: Int)

    private val windows = ConcurrentHashMap<String, Window>()

    fun check(key: String) {
        val w = windows[key] ?: return
        if (Instant.now().isAfter(w.start.plus(WINDOW))) {
            windows.remove(key)
        } else if (w.failures >= MAX_FAILURES) {
            throw ApiException(HttpStatus.TOO_MANY_REQUESTS, "여러 번 틀려서 잠시 막아 뒀어요. 10분 뒤에 다시 해 주세요.")
        }
    }

    fun fail(key: String) {
        if (windows.size > 10_000) windows.clear()
        val now = Instant.now()
        windows.compute(key) { _, w ->
            if (w == null || now.isAfter(w.start.plus(WINDOW))) Window(now, 1) else w.apply { failures++ }
        }
    }

    companion object {
        private val WINDOW = Duration.ofMinutes(10)
        private const val MAX_FAILURES = 10

        /** Render처럼 프록시 뒤에서 돌 때는 X-Forwarded-For의 첫 주소가 실제 접속한 곳이다. */
        fun clientKey(request: HttpServletRequest): String =
            request.getHeader("X-Forwarded-For")?.substringBefore(',')?.trim()?.takeIf { it.isNotEmpty() }
                ?: request.remoteAddr
    }
}
