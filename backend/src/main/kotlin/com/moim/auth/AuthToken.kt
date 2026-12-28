package com.moim.auth

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant

@Entity
@Table(name = "auth_tokens")
class AuthToken(
    @Id
    @Column(length = 64)
    val token: String,

    @Column(nullable = false)
    var userId: Long,

    @Column(nullable = false)
    val createdAt: Instant = Instant.now(),
)

interface AuthTokenRepository : JpaRepository<AuthToken, String> {
    fun findAllByUserId(userId: Long): List<AuthToken>
    fun deleteAllByUserId(userId: Long)
}

/**
 * 같은 사람이 다른 브라우저로 옮겨 갈 때 쓰는 짧은 이어받기 코드.
 * 카카오톡 안 브라우저 → 휴대폰 브라우저, 아이폰 Safari → 홈 화면 앱처럼 저장 공간이 따로인 경우에 로그인을 이어 준다.
 */
@Entity
@Table(name = "login_handoffs")
class LoginHandoff(
    @Id
    @Column(length = 64)
    val code: String,

    @Column(nullable = false)
    val userId: Long,

    @Column(nullable = false)
    val expiresAt: Instant,
)

interface LoginHandoffRepository : JpaRepository<LoginHandoff, String> {
    fun deleteAllByExpiresAtBefore(time: Instant)
    fun deleteAllByUserId(userId: Long)
}
