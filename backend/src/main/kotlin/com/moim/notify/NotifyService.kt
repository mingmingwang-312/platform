package com.moim.notify

import com.moim.common.BadRequestException
import com.moim.group.Access
import com.moim.group.GroupRepository
import com.moim.kakao.KakaoMessageService
import com.moim.push.PushMessage
import com.moim.push.PushService
import com.moim.user.UserDto
import com.moim.user.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

data class NotificationDto(
    val id: Long,
    val type: NotificationType,
    val groupId: Long,
    val groupName: String?,
    val postId: Long?,
    val actor: UserDto?,
    val text: String,
    val read: Boolean,
    val createdAt: Instant,
)

data class MessageDto(
    val id: Long,
    val groupId: Long,
    val groupName: String?,
    val sender: UserDto,
    val body: String,
    val askProfile: Boolean,
    val read: Boolean,
    val createdAt: Instant,
)

data class UnreadDto(val notifications: Long, val messages: Long)

@Service
class NotifyService(
    private val notifications: NotificationRepository,
    private val messages: DirectMessageRepository,
    private val users: UserRepository,
    private val groups: GroupRepository,
    private val access: Access,
    private val push: PushService,
    private val kakaoMessage: KakaoMessageService,
) {
    /**
     * 앱 안 알림을 남긴다. 공지·태그(답글 포함) 알림은 휴대폰 알림(웹 푸시)과 카카오톡 메시지로도 보낸다.
     */
    @Transactional
    fun notify(
        userIds: Collection<Long>,
        type: NotificationType,
        groupId: Long,
        postId: Long?,
        actorId: Long?,
        text: String,
        sendPush: Boolean = type == NotificationType.NOTICE || type == NotificationType.MENTION,
    ) {
        val targets = userIds.toSet() - setOfNotNull(actorId)
        if (targets.isEmpty()) return
        notifications.saveAll(targets.map { Notification(it, type, groupId, postId, actorId, text.take(200)) })
        if (sendPush) {
            val url = when {
                postId != null && type == NotificationType.NOTICE -> "/g/$groupId/notice/$postId"
                postId != null -> "/p/$postId"
                else -> "/g/$groupId"
            }
            val groupName = groups.findById(groupId).orElse(null)?.name ?: "Gruping"
            push.send(targets, PushMessage(groupName, text, url, postId?.let { "post-$it" }))
            if (actorId != null) kakaoMessage.send(actorId, targets, groupName, text, url)
        }
    }

    @Transactional
    fun sendMessage(groupId: Long, senderId: Long, receiverId: Long, body: String, askProfile: Boolean): MessageDto {
        access.manager(groupId, senderId)
        access.member(groupId, receiverId)
        val text = body.trim()
        if (text.isEmpty()) throw BadRequestException("메시지를 적어 주세요.")
        if (text.length > 1000) throw BadRequestException("메시지는 1000자까지 쓸 수 있어요.")
        val saved = messages.save(DirectMessage(groupId, senderId, receiverId, text, askProfile))
        return toDto(saved)
    }

    @Transactional(readOnly = true)
    fun listNotifications(userId: Long): List<NotificationDto> {
        val list = notifications.findTop100ByUserIdOrderByIdDesc(userId)
        val userMap = users.findAllById(list.mapNotNull { it.actorId }.toSet()).associateBy { it.id }
        // 같은 사람도 모임마다 닉네임이 다를 수 있어서 모임별로 찾는다.
        val members = list.map { it.groupId }.toSet().associateWith(access::membershipMap)
        val groupMap = groups.findAllById(list.map { it.groupId }.toSet()).associateBy { it.id }
        return list.map {
            NotificationDto(
                it.id, it.type, it.groupId, groupMap[it.groupId]?.name, it.postId,
                it.actorId?.let { a -> userMap[a]?.let { u -> UserDto.of(u, members[it.groupId]?.get(a)) } }, it.text, it.read, it.createdAt,
            )
        }
    }

    @Transactional(readOnly = true)
    fun listMessages(userId: Long): List<MessageDto> = messages.findTop100ByReceiverIdOrderByIdDesc(userId).map(::toDto)

    @Transactional
    fun readAllNotifications(userId: Long) = notifications.findAllByUserIdAndReadFalse(userId).forEach { it.read = true }

    @Transactional
    fun readAllMessages(userId: Long) = messages.findAllByReceiverIdAndReadFalse(userId).forEach { it.read = true }

    @Transactional(readOnly = true)
    fun unread(userId: Long) = UnreadDto(
        notifications.countByUserIdAndReadFalse(userId),
        messages.countByReceiverIdAndReadFalse(userId),
    )

    private fun toDto(m: DirectMessage) = MessageDto(
        m.id, m.groupId, groups.findById(m.groupId).orElse(null)?.name,
        UserDto.of(access.user(m.senderId), access.membershipMap(m.groupId)[m.senderId]), m.body, m.askProfile, m.read, m.createdAt,
    )
}
