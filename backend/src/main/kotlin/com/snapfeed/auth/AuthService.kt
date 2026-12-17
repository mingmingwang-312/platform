package com.snapfeed.auth

import com.snapfeed.common.BadRequestException
import com.snapfeed.common.ConflictException
import com.snapfeed.common.UnauthorizedException
import com.snapfeed.user.User
import com.snapfeed.user.UserRepository
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val tokenRepository: AuthTokenRepository,
) {
    private val passwordEncoder = BCryptPasswordEncoder()
    private val random = SecureRandom()
    private val tokenLifetime = Duration.ofDays(30)

    @Transactional
    fun signup(username: String, password: String, displayName: String): Pair<String, User> {
        val normalized = username.trim().lowercase()
        if (!USERNAME_PATTERN.matches(normalized)) {
            throw BadRequestException("아이디는 영문 소문자, 숫자, 밑줄(_), 마침표(.)로 3~30자여야 합니다.")
        }
        if (userRepository.existsByUsername(normalized)) {
            throw ConflictException("이미 사용 중인 아이디입니다.")
        }
        val user = userRepository.save(
            User(
                username = normalized,
                displayName = displayName.trim().ifBlank { normalized },
                passwordHash = passwordEncoder.encode(password)!!,
            )
        )
        return issueToken(user) to user
    }

    @Transactional
    fun login(username: String, password: String): Pair<String, User> {
        val user = userRepository.findByUsername(username.trim().lowercase())
        if (user == null || !passwordEncoder.matches(password, user.passwordHash)) {
            throw UnauthorizedException("아이디 또는 비밀번호가 올바르지 않습니다.")
        }
        return issueToken(user) to user
    }

    @Transactional
    fun logout(rawToken: String) {
        tokenRepository.deleteByTokenHash(hash(rawToken))
    }

    @Transactional(readOnly = true)
    fun authenticate(rawToken: String): Long? {
        val token = tokenRepository.findWithUser(hash(rawToken)) ?: return null
        if (token.expiresAt.isBefore(Instant.now())) return null
        return token.user.id
    }

    private fun issueToken(user: User): String {
        val bytes = ByteArray(32).also(random::nextBytes)
        val raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        tokenRepository.save(AuthToken(tokenHash = hash(raw), user = user, expiresAt = Instant.now().plus(tokenLifetime)))
        return raw
    }

    private fun hash(raw: String): String =
        MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }

    companion object {
        val USERNAME_PATTERN = Regex("^[a-z0-9_.]{3,30}$")
    }
}
