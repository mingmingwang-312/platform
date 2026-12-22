package com.moim.auth

import com.moim.common.BadRequestException
import com.moim.common.NotFoundException
import com.moim.user.User
import com.moim.user.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.HexFormat

@Service
class AuthService(
    private val tokens: AuthTokenRepository,
    private val handoffs: LoginHandoffRepository,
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
        // 이름은 카카오를 처음 연결할 때만 가져온다. 다시 로그인해도 직접 바꾼 닉네임은 그대로 둔다.
        if (existing == null) profile.nickname?.let { user.name = cleanName(it) }
        profile.profileImageUrl?.let { user.profileImageUrl = it }
        return issue(user) to user
    }

    /** 게스트의 복구 코드. 없으면 새로 만들고, [rotate]면 예전 코드를 버리고 새로 만든다. */
    @Transactional
    fun recoveryCode(userId: Long, rotate: Boolean = false): String {
        val user = users.findById(userId).orElseThrow { NotFoundException("사용자를 찾을 수 없어요.") }
        if (!user.guest) throw BadRequestException("카카오로 로그인하면 어느 기기에서든 들어올 수 있어요.")
        if (rotate || user.recoveryCode == null) {
            var code: String
            do code = newRecoveryCode() while (users.findByRecoveryCode(code) != null)
            user.recoveryCode = code
        }
        return user.recoveryCode!!
    }

    /** 복구 코드로 예전 게스트 계정에 다시 들어온다. */
    @Transactional
    fun recover(rawCode: String): Pair<String, User> {
        val code = normalizeRecoveryCode(rawCode)
        val user = code?.let(users::findByRecoveryCode)
            ?: throw BadRequestException("복구 코드가 맞지 않아요. 다시 확인해 주세요.")
        if (!user.guest) throw BadRequestException("카카오가 연결된 계정이에요. 카카오로 로그인해 주세요.")
        return issue(user) to user
    }

    @Transactional
    fun logout(token: String) = tokens.deleteById(token)

    /** 다른 브라우저에서 같은 계정으로 이어 들어갈 코드. 30분 동안 쓸 수 있다. */
    @Transactional
    fun createHandoff(userId: Long): String {
        handoffs.deleteAllByExpiresAtBefore(Instant.now())
        val code = HexFormat.of().formatHex(ByteArray(24).also(random::nextBytes))
        handoffs.save(LoginHandoff(code, userId, Instant.now().plus(HANDOFF_TTL)))
        return code
    }

    @Transactional
    fun useHandoff(code: String): Pair<String, User> {
        val handoff = handoffs.findById(code.trim()).orElse(null)?.takeIf { it.expiresAt.isAfter(Instant.now()) }
            ?: throw NotFoundException("링크가 만료됐어요. 다시 열어 주세요.")
        val user = users.findById(handoff.userId).orElseThrow { NotFoundException("사용자를 찾을 수 없어요.") }
        return issue(user) to user
    }

    private fun issue(user: User): String {
        val bytes = ByteArray(32).also(random::nextBytes)
        val token = HexFormat.of().formatHex(bytes)
        tokens.save(AuthToken(token, user.id))
        return token
    }

    private fun newRecoveryCode(): String =
        (1..RECOVERY_LENGTH).map { RECOVERY_ALPHABET[random.nextInt(RECOVERY_ALPHABET.length)] }.joinToString("")

    companion object {
        /** 헷갈리기 쉬운 0/O, 1/I/L은 뺐다. 31글자 × 10자리라 아무렇게나 넣어서 맞히기는 사실상 불가능하다. */
        const val RECOVERY_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        const val RECOVERY_LENGTH = 10

        /** 띄어쓰기·하이픈·소문자를 정리한다. 형식이 틀리면 null. */
        fun normalizeRecoveryCode(raw: String): String? {
            val c = raw.uppercase().filter { it.isLetterOrDigit() }
            return c.takeIf { it.length == RECOVERY_LENGTH && it.all(RECOVERY_ALPHABET::contains) }
        }

        private val HANDOFF_TTL: Duration = Duration.ofMinutes(30)

        fun cleanBio(bio: String): String? {
            val b = bio.trim().replace(Regex("\\s+"), " ")
            if (b.length > 30) throw BadRequestException("한 줄 소개는 30자까지 쓸 수 있어요.")
            return b.ifEmpty { null }
        }

        fun cleanName(name: String): String {
            val n = name.trim().replace(Regex("\\s+"), " ")
            if (n.isEmpty()) throw BadRequestException("이름을 적어 주세요.")
            if (n.length > 20) throw BadRequestException("이름은 20자까지 쓸 수 있어요.")
            return n
        }
    }
}
