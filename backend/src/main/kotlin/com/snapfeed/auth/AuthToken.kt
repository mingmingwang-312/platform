package com.snapfeed.auth

import com.snapfeed.user.User
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.time.Instant

/** 로그인 토큰. 원본 토큰은 저장하지 않고 SHA-256 해시만 저장한다. */
@Entity
@Table(name = "auth_tokens")
class AuthToken(
    @Column(nullable = false, unique = true, length = 64)
    val tokenHash: String,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    val user: User,

    @Column(nullable = false)
    val expiresAt: Instant,

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,
)

interface AuthTokenRepository : JpaRepository<AuthToken, Long> {
    @Query("select t from AuthToken t join fetch t.user where t.tokenHash = :tokenHash")
    fun findWithUser(tokenHash: String): AuthToken?

    fun deleteByTokenHash(tokenHash: String)
}
