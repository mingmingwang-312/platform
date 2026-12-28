package com.moim.push

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant

/** 휴대폰·브라우저 하나의 푸시 구독. 한 사람이 여러 기기를 쓸 수 있다. */
@Entity
@Table(name = "push_subscriptions")
class PushSubscription(
    @Column(nullable = false) var userId: Long,
    @Column(nullable = false, unique = true, length = 1000) val endpoint: String,
    @Column(nullable = false, length = 200) var p256dh: String,
    @Column(nullable = false, length = 100) var auth: String,
    @Column(nullable = false) val createdAt: Instant = Instant.now(),
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)

/** 서버 설정 값(지금은 VAPID 키). 환경변수 없이도 첫 실행 때 만든 키를 계속 쓴다. */
@Entity
@Table(name = "app_settings")
class AppSetting(
    @Id @Column(name = "setting_name", length = 100) val name: String,
    @Column(name = "setting_value", nullable = false, length = 1000) var value: String,
)

interface PushSubscriptionRepository : JpaRepository<PushSubscription, Long> {
    fun findByEndpoint(endpoint: String): PushSubscription?
    fun findAllByUserIdIn(userIds: Collection<Long>): List<PushSubscription>
    fun deleteAllByUserId(userId: Long)
}

interface AppSettingRepository : JpaRepository<AppSetting, String>
