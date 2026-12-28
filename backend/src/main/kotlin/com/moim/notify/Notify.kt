package com.moim.notify

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant

enum class NotificationType { MENTION, NOTICE, JOIN_REQUEST, APPROVED, REJECTED, ROLE }

/** 앱 안 알림. */
@Entity
@Table(name = "notifications")
class Notification(
    @Column(nullable = false) val userId: Long,
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) val type: NotificationType,
    @Column(nullable = false) val groupId: Long,
    val postId: Long?,
    val actorId: Long?,
    @Column(nullable = false, length = 200) val text: String,
    @Column(nullable = false) var read: Boolean = false,
    @Column(nullable = false) val createdAt: Instant = Instant.now(),
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)

/** 운영진이 멤버(주로 게스트)에게 보내는 메시지. askProfile이면 '프로필 이름 바꾸기' 버튼이 같이 간다. */
@Entity
@Table(name = "direct_messages")
class DirectMessage(
    @Column(nullable = false) val groupId: Long,
    @Column(nullable = false) val senderId: Long,
    @Column(nullable = false) val receiverId: Long,
    @Column(nullable = false, length = 1000) val body: String,
    @Column(nullable = false) val askProfile: Boolean,
    @Column(nullable = false) var read: Boolean = false,
    @Column(nullable = false) val createdAt: Instant = Instant.now(),
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)

interface NotificationRepository : JpaRepository<Notification, Long> {
    fun findTop100ByUserIdOrderByIdDesc(userId: Long): List<Notification>
    fun findAllByUserIdAndReadFalse(userId: Long): List<Notification>
    fun countByUserIdAndReadFalse(userId: Long): Long
    fun existsByUserIdAndGroupIdAndTypeAndReadFalse(userId: Long, groupId: Long, type: NotificationType): Boolean
    fun deleteAllByGroupId(groupId: Long)
    fun deleteAllByUserIdOrActorId(userId: Long, actorId: Long)
}

interface DirectMessageRepository : JpaRepository<DirectMessage, Long> {
    fun findTop100ByReceiverIdOrderByIdDesc(receiverId: Long): List<DirectMessage>
    fun findAllByReceiverIdAndReadFalse(receiverId: Long): List<DirectMessage>
    fun countByReceiverIdAndReadFalse(receiverId: Long): Long
    fun deleteAllByGroupId(groupId: Long)
    fun deleteAllBySenderIdOrReceiverId(senderId: Long, receiverId: Long)
}
