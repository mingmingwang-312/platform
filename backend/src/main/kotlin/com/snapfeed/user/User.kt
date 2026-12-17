package com.snapfeed.user

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "users")
class User(
    @Column(nullable = false, unique = true, length = 30)
    var username: String,

    @Column(nullable = false, length = 50)
    var displayName: String,

    @Column(nullable = false)
    var passwordHash: String,

    @Column(length = 300)
    var bio: String = "",

    var avatarPath: String? = null,

    @Column(nullable = false)
    val createdAt: Instant = Instant.now(),

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,
)
