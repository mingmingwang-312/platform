package com.moim.auth

import com.moim.common.BadRequestException
import com.moim.common.NotFoundException
import com.moim.user.User
import com.moim.user.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom
import java.util.HexFormat

@Service
class AuthService(
    private val tokens: AuthTokenRepository,
    private val users: UserRepository,
    private val kakao: KakaoClient,
) {
    private val random = SecureRandom()

    @Transactional(readOnly = true)
    fun authenticate(token: String): Long? = tokens.findById(token).orElse(null)?.userId

    /** 이름만 적고 들어오는 게스트. 별도 가입 없음. */
    @Transactional
    fun guest(name: String): Pair<String, User> {
        val user = users.save(User(name = cleanName(name)))
        return issue(user) to user
    }

    /**
     * 카카오 로그인. 이미 카카오로 들어온 적이 있으면 그 계정으로, 게스트로 쓰던 중이면 그 게스트 계정에 카카오를 연결한다.
     */
    @Transactional
    fun kakaoLogin(code: String, redirectUri: String, currentUserId: Long?): Pair<String, User> {
        val profile = kakao.fetchProfile(code, redirectUri)
        val existing = users.findByKakaoId(profile.id)
        val user = when {
            existing != null -> existing
            currentUserId != null -> users.findById(currentUserId).orElseThrow { NotFoundException("사용자를 찾을 수 없어요.") }
                .also { it.kakaoId = profile.id }
            else -> users.save(User(name = cleanName(profile.nickname ?: "카카오 사용자"), kakaoId = profile.id))
        }
        profile.nickname?.let { user.name = cleanName(it) }
        profile.profileImageUrl?.let { user.profileImageUrl = it }
        return issue(user) to user
    }

    @Transactional
    fun logout(token: String) = tokens.deleteById(token)

    private fun issue(user: User): String {
        val bytes = ByteArray(32).also(random::nextBytes)
        val token = HexFormat.of().formatHex(bytes)
        tokens.save(AuthToken(token, user.id))
        return token
    }

    companion object {
        fun cleanName(name: String): String {
            val n = name.trim().replace(Regex("\\s+"), " ")
            if (n.isEmpty()) throw BadRequestException("이름을 적어 주세요.")
            if (n.length > 20) throw BadRequestException("이름은 20자까지 쓸 수 있어요.")
            return n
        }
    }
}
