package com.moim.group

import com.moim.nowKst
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.time.LocalDateTime

/** 모임방. 날짜·장소는 갖지 않고, 일정은 '일정 공지'로 올린다. */
@Entity
@Table(name = "meetup_groups")
class Group(
    @Column(nullable = false, length = 40)
    var name: String,

    @Column(length = 500)
    var intro: String?,

    /** 참석 정원. null이면 정원 없음. */
    var capacity: Int?,

    /** 자동 종료 일시(한국 시간). null이면 직접 종료할 때까지 계속. */
    var autoEndAt: LocalDateTime?,

    @Column(nullable = false)
    var approvalRequired: Boolean,

    @Column(nullable = false, unique = true, length = 16)
    var inviteCode: String,

    @Column(nullable = false)
    val ownerId: Long,

    var endedAt: Instant? = null,

    /** 모임 아이콘. 이모지 하나 또는 올린 사진 주소(/uploads/...). null이면 이름 첫 글자를 보여 준다. */
    @Column(length = 200)
    var icon: String? = null,

    @Column(nullable = false)
    val createdAt: Instant = Instant.now(),

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    val ended: Boolean get() = endedAt != null || autoEndAt?.isBefore(nowKst()) == true
}

enum class Role { OWNER, MANAGER, MEMBER }
enum class MemberStatus { PENDING, ACTIVE, LEFT }

@Entity
@Table(name = "memberships", uniqueConstraints = [UniqueConstraint(columnNames = ["groupId", "userId"])])
class Membership(
    @Column(nullable = false)
    val groupId: Long,

    @Column(nullable = false)
    val userId: Long,

    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10)
    var role: Role,

    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10)
    var status: MemberStatus,

    @Column(nullable = false)
    var joinedAt: Instant = Instant.now(),

    /** 이 시각 이후에 올라온 글을 '새 글'로 센다. */
    @Column(nullable = false)
    var lastReadAt: Instant = Instant.now(),

    /** 이 모임에서만 쓰는 닉네임. null이면 기본 닉네임(User.name). */
    @Column(length = 20)
    var nickname: String? = null,

    /** 이 모임에서만 쓰는 한 줄 소개. null이면 기본 소개(User.bio). */
    @Column(length = 30)
    var bio: String? = null,

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
) {
    val canManage: Boolean get() = status == MemberStatus.ACTIVE && (role == Role.OWNER || role == Role.MANAGER)
}

interface GroupRepository : JpaRepository<Group, Long> {
    fun findByInviteCode(code: String): Group?
}

interface MembershipRepository : JpaRepository<Membership, Long> {
    fun findByGroupIdAndUserId(groupId: Long, userId: Long): Membership?
    fun findAllByUserIdAndStatusIn(userId: Long, statuses: Collection<MemberStatus>): List<Membership>
    fun findAllByGroupIdAndStatus(groupId: Long, status: MemberStatus): List<Membership>
    fun findAllByGroupId(groupId: Long): List<Membership>
    fun countByGroupIdAndStatus(groupId: Long, status: MemberStatus): Long
    fun deleteAllByGroupId(groupId: Long)
}
