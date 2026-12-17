package com.snapfeed.auth

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor

/** Authorization: Bearer 토큰이 있으면 사용자 id를 요청 속성에 넣는다. 접근 차단은 [LoginUser]가 담당한다. */
@Component
class AuthInterceptor(private val authService: AuthService) : HandlerInterceptor {

    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        val token = extractToken(request)
        if (token != null) {
            authService.authenticate(token)?.let { request.setAttribute(USER_ID_ATTRIBUTE, it) }
        }
        return true
    }

    companion object {
        const val USER_ID_ATTRIBUTE = "snapfeed.userId"

        fun extractToken(request: HttpServletRequest): String? =
            request.getHeader("Authorization")
                ?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }
                ?.substring(7)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
    }
}
