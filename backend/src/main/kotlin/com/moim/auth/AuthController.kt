package com.moim.auth

import com.moim.common.BadRequestException
import com.moim.common.NotFoundException
import com.moim.config.MoimProperties
import com.moim.user.UserDto
import com.moim.user.UserRepository
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

data class GuestRequest(val name: String)
data class KakaoLoginRequest(val code: String, val redirectUri: String)
data class AuthResponse(val token: String, val user: UserDto)
data class UpdateMeRequest(val name: String)
data class RecoverRequest(val code: String)
data class RecoveryCodeResponse(val code: String)
data class ConfigResponse(val kakaoLogin: Boolean)

@RestController
@RequestMapping("/api")
class AuthController(
    private val authService: AuthService,
    private val users: UserRepository,
    private val kakao: KakaoClient,
    private val properties: MoimProperties,
    private val limiter: RecoveryLimiter,
) {
    @GetMapping("/config")
    fun config() = ConfigResponse(kakaoLogin = properties.kakao.enabled)

    @GetMapping("/auth/kakao/url")
    fun kakaoUrl(@RequestParam redirectUri: String) = mapOf("url" to kakao.authorizeUrl(redirectUri))

    @PostMapping("/auth/guest")
    @ResponseStatus(HttpStatus.CREATED)
    fun guest(@RequestBody req: GuestRequest): AuthResponse {
        val (token, user) = authService.guest(req.name)
        return AuthResponse(token, UserDto.of(user))
    }

    @PostMapping("/auth/kakao")
    fun kakao(@RequestBody req: KakaoLoginRequest, @LoginUser userId: Long?): AuthResponse {
        val (token, user) = authService.kakaoLogin(req.code, req.redirectUri, userId)
        return AuthResponse(token, UserDto.of(user))
    }

    @PostMapping("/auth/recover")
    fun recover(@RequestBody req: RecoverRequest, request: HttpServletRequest): AuthResponse {
        val client = RecoveryLimiter.clientKey(request)
        limiter.check(client)
        try {
            val (token, user) = authService.recover(req.code)
            return AuthResponse(token, UserDto.of(user))
        } catch (e: BadRequestException) {
            limiter.fail(client)
            throw e
        }
    }

    @GetMapping("/me/recovery")
    fun recoveryCode(@LoginUser userId: Long) = RecoveryCodeResponse(authService.recoveryCode(userId))

    @PostMapping("/me/recovery/rotate")
    fun rotateRecoveryCode(@LoginUser userId: Long) = RecoveryCodeResponse(authService.recoveryCode(userId, rotate = true))

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(request: HttpServletRequest) {
        AuthInterceptor.extractToken(request)?.let(authService::logout)
    }

    @GetMapping("/me")
    @Transactional(readOnly = true)
    fun me(@LoginUser userId: Long): UserDto =
        UserDto.of(users.findById(userId).orElseThrow { NotFoundException("사용자를 찾을 수 없어요.") })

    @PatchMapping("/me")
    @Transactional
    fun updateMe(@LoginUser userId: Long, @RequestBody req: UpdateMeRequest): UserDto {
        val user = users.findById(userId).orElseThrow { NotFoundException("사용자를 찾을 수 없어요.") }
        user.name = AuthService.cleanName(req.name)
        return UserDto.of(user)
    }
}
