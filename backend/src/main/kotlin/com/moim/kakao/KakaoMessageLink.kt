package com.moim.kakao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant

/**
 * 카카오톡 메시지 알림을 켠 사람. 켜 둔 사람끼리만 주고받는다.
 * 토큰은 이 사람이 쓴 공지·태그를 이 사람 이름으로 보낼 때 쓴다. 받기만 할 때는 필요 없다.
 */
@Entity
@Table(name = "kakao_message_links")
class KakaoMessageLink(
    @Id
    val userId: Long,

    @Column(nullable = false, length = 1000)
    var accessToken: String,

    @Column(nullable = false)
    var accessExpiresAt: Instant,

    @Column(length = 1000)
    var refreshToken: String?,

    /** 카카오 연결이 끊겨 다시 동의를 받아야 보낼 수 있는 상태. */
    @Column(nullable = false)
    var expired: Boolean = false,

    /** 마지막으로 보낼 때 생긴 문제. 잘 보냈으면 null. */
    @Column(length = 200)
    var lastError: String? = null,

    /** 마지막으로 카톡이 나간 때와 받은 사람 수. */
    var lastSentAt: Instant? = null,
    var lastSentCount: Int? = null,

    @Column(nullable = false)
    val createdAt: Instant = Instant.now(),
)

interface KakaoMessageLinkRepository : JpaRepository<KakaoMessageLink, Long>
