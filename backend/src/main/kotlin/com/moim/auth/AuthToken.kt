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
}
