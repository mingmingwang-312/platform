package com.snapfeed.auth

import com.snapfeed.common.UserSummary
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import com.snapfeed.user.UserService

data class SignupRequest(
    @field:NotBlank(message = "아이디를 입력해 주세요.")
    val username: String,
    @field:Size(min = 8, max = 72, message = "비밀번호는 8자 이상 72자 이하로 입력해 주세요.")
    val password: String,
    @field:Size(max = 50, message = "이름은 50자 이하로 입력해 주세요.")
    val displayName: String = "",
)

data class LoginRequest(
    @field:NotBlank(message = "아이디를 입력해 주세요.")
    val username: String,
    @field:NotBlank(message = "비밀번호를 입력해 주세요.")
    val password: String,
)

data class AuthResponse(val token: String, val user: UserSummary)

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authService: AuthService,
    private val userService: UserService,
) {

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    fun signup(@Valid @RequestBody request: SignupRequest): AuthResponse {
        val (token, user) = authService.signup(request.username, request.password, request.displayName)
        return AuthResponse(token, UserSummary.of(user))
    }

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): AuthResponse {
        val (token, user) = authService.login(request.username, request.password)
        return AuthResponse(token, UserSummary.of(user))
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(request: HttpServletRequest) {
        AuthInterceptor.extractToken(request)?.let(authService::logout)
    }

    @GetMapping("/me")
    fun me(@LoginUser userId: Long): UserSummary = userService.summary(userId)
}
