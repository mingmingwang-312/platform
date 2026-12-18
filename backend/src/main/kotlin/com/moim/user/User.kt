package com.moim.user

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

    @Column(nullable = false, length = 7)
    var color: String = PALETTE.random(),

    @Column(nullable = false)
    val createdAt: Instant = Instant.now(),

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    val guest: Boolean get() = kakaoId == null

    companion object {
        val PALETTE = listOf("#9FC3B0", "#E8B79A", "#A9B8DA", "#F2C94C", "#D7B5D8", "#B8D4E3", "#E3C9A0", "#C6D8A8")
    }
}

interface UserRepository : JpaRepository<User, Long> {
    fun findByKakaoId(kakaoId: Long): User?
}

data class UserDto(
    val id: Long,
    val name: String,
    val color: String,
    val profileImageUrl: String?,
    val guest: Boolean,
) {
    companion object {
        fun of(u: User) = UserDto(u.id, u.name, u.color, u.profileImageUrl, u.guest)
    }
}
