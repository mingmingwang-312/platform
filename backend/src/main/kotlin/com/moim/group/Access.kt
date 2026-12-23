package com.moim.group

import com.moim.common.ForbiddenException
import com.moim.common.NotFoundException
import com.moim.user.User
import com.moim.user.UserRepository
import org.springframework.stereotype.Component

/** 모임 접근 권한 확인. */
@Component
class Access(
    private val groups: GroupRepository,
    private val memberships: MembershipRepository,
    private val users: UserRepository,
) {
    fun group(groupId: Long): Group =
        groups.findById(groupId).orElseThrow { NotFoundException("모임을 찾을 수 없어요.") }

    fun user(userId: Long): User =
        users.findById(userId).orElseThrow { NotFoundException("사용자를 찾을 수 없어요.") }

    fun member(groupId: Long, userId: Long): Membership {
        val m = memberships.findByGroupIdAndUserId(groupId, userId)
        if (m == null || m.status != MemberStatus.ACTIVE) throw ForbiddenException("모임 멤버만 볼 수 있어요.")
        return m
    }

    fun manager(groupId: Long, userId: Long): Membership {
        val m = member(groupId, userId)
        if (!m.canManage) throw ForbiddenException("방장·부방장만 할 수 있어요.")
        return m
    }

    fun owner(groupId: Long, userId: Long): Membership {
        val m = member(groupId, userId)
        if (m.role != Role.OWNER) throw ForbiddenException("방장만 할 수 있어요.")
        return m
    }

    /** 끝난 모임에는 새 글·참석 변경을 막는다. */
    fun open(group: Group) {
        if (group.ended) throw ForbiddenException("끝난 모임이에요.")
    }

    fun activeMembers(groupId: Long): List<Membership> =
        memberships.findAllByGroupIdAndStatus(groupId, MemberStatus.ACTIVE)

    /** 모임을 거쳐 간 모든 사람(나간 사람 포함)의 멤버십. 옛 글에도 닉네임을 보여 주려고 쓴다. */
    fun membershipMap(groupId: Long): Map<Long, Membership> =
        memberships.findAllByGroupId(groupId).associateBy { it.userId }

    /** 이 모임에서 보이는 이름. */
    fun displayName(groupId: Long, userId: Long): String =
        memberships.findByGroupIdAndUserId(groupId, userId)?.nickname ?: user(userId).name

    /** 내가 들어가 있는 모임들(끝난 모임 포함). */
    fun myGroups(userId: Long): List<Group> =
        groups.findAllById(memberships.findAllByUserIdAndStatusIn(userId, listOf(MemberStatus.ACTIVE)).map { it.groupId })

    fun managerIds(groupId: Long): List<Long> = activeMembers(groupId).filter { it.canManage }.map { it.userId }
}
