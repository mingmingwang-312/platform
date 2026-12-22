package com.moim.user

import com.moim.group.Membership
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant

/** 이용자. 카카오로 들어오면 kakaoId가 채워지고, 이름만 적고 들어온 사람은 게스트다. */
@Entity
@Table(name = "users")
class User(
    @Column(nullable = false, length = 30)
    var name: String,

    @Column(unique = true)
    var kakaoId: Long? = null,

    var profileImageUrl: String? = null,

    /** 게스트가 다른 브라우저·기기에서 자기 계정으로 다시 들어올 때 쓰는 복구 코드. 처음 볼 때 만든다. */
    @Column(unique = true, length = 10)
    var recoveryCode: String? = null,

    /** 프로필 창에 보이는 한 줄 소개. 비어 있으면 null. */
    @Column(length = 30)
    var bio: String? = null,

    @Column(nullable = false, length = 7)
    var color: String = PALETTE.random(),

    @Column(nullable = false)
    val createdAt: Instant = Instant.now(),

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    val guest: Boolean get() = kakaoId == null

    companion object {
        val PALETTE = listOf("#C7C4C1", "#E3CBBF", "#D8CDBB", "#F1EFEC", "#E6D9C9", "#DCD6CF", "#CFC3B0", "#E8D5CC")
    }
}

interface UserRepository : JpaRepository<User, Long> {
    fun findByKakaoId(kakaoId: Long): User?
    fun findByRecoveryCode(recoveryCode: String): User?
}

data class UserDto(
    val id: Long,
    val name: String,
    val color: String,
    val profileImageUrl: String?,
    val guest: Boolean,
    val bio: String?,
) {
    companion object {
        /** [member]를 주면 그 모임에서만 쓰는 닉네임·소개를 쓴다. 따로 정하지 않은 것은 기본 프로필대로. */
        fun of(u: User, member: Membership? = null) =
            UserDto(u.id, member?.nickname ?: u.name, u.color, u.profileImageUrl, u.guest, member?.bio ?: u.bio)
    }
}
