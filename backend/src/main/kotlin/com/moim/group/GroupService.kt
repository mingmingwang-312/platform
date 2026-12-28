package com.moim.group

import com.moim.KST
import com.moim.nowKst
import com.moim.auth.AuthService
import com.moim.common.BadRequestException
import com.moim.common.ForbiddenException
import com.moim.common.NotFoundException
import com.moim.notify.DirectMessageRepository
import com.moim.notify.NotificationRepository
import com.moim.notify.NotificationType
import com.moim.notify.NotifyService
import com.moim.post.AttendanceStatus
import com.moim.post.CreatePostRequest
import com.moim.post.PlaceDto
import com.moim.post.PostRepository
import com.moim.post.PostService
import com.moim.post.PostType
import com.moim.user.UserDto
import com.moim.user.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDateTime

data class GroupRequest(
    val name: String = "",
    val intro: String? = null,
    val capacity: Int? = null,
    val autoEndAt: LocalDateTime? = null,
    val approvalRequired: Boolean = false,
    /** 보내지 않으면(null) 그대로 두고, 빈 글자를 보내면 지운다. */
    val icon: String? = null,
    /** 종료 없는 게시판 방으로 만들지. 만들 때만 정한다. */
    val board: Boolean = false,
    /** 소모임을 연결된 방에도 보여 줄지. 보내지 않으면(null) 그대로 둔다. */
    val shared: Boolean? = null,
)

data class ScheduleDto(
    val postId: Long,
    val title: String?,
    val eventAt: LocalDateTime?,
    val placeName: String?,
    val going: Long,
    val myStatus: AttendanceStatus?,
    val attendanceEnabled: Boolean,
)

data class NoticeBriefDto(val id: Long, val title: String?, val eventAt: LocalDateTime?, val placeName: String?, val going: Long?)

data class GroupDto(
    val id: Long,
    val name: String,
    val icon: String?,
    val intro: String?,
    val owner: UserDto,
    val myRole: Role?,
    val myStatus: MemberStatus?,
    /** 이 모임에서만 쓰는 내 닉네임. 정하지 않았으면 null. */
    val myNickname: String?,
    /** 이 모임에서만 쓰는 내 한 줄 소개. 정하지 않았으면 null. */
    val myBio: String?,
    val ended: Boolean,
    val endedAt: LocalDateTime?,
    val memberCount: Long,
    val capacity: Int?,
    val approvalRequired: Boolean,
    val autoEndAt: LocalDateTime?,
    val next: ScheduleDto?,
    val newPosts: Long,
    val pendingCount: Long,
    val mentioned: Boolean,
    val inviteCode: String?,
    val notices: List<NoticeBriefDto>?,
    val createdAt: Instant,
    /** 종료 없는 게시판 방인지. */
    val board: Boolean,
    /** 게시판 방에서 지금 볼 수 있는 진행 중인 소모임 수. */
    val meetupCount: Int,
    /** 소모임이면 연 방 이름. */
    val boardName: String?,
    /** 소모임을 연결된 방에도 보여 주는지. */
    val shared: Boolean,
    /** 게시판 방(소모임이면 연 방)과 연결된 방 이름들. 멤버에게만 준다. */
    val linkedRooms: List<String>,
)

data class MyGroupsDto(val active: List<GroupDto>, val ended: List<GroupDto>)

data class MemberDto(val user: UserDto, val role: Role, val status: MemberStatus, val joinedAt: Instant, val room: String?)
data class MembersDto(val members: List<MemberDto>, val pending: List<MemberDto>)
data class JoinResult(val groupId: Long, val status: MemberStatus, val attending: Boolean)
data class RoleRequest(val role: Role)
data class GroupProfileRequest(val nickname: String? = null, val bio: String? = null)

@Service
class GroupService(
    private val groups: GroupRepository,
    private val memberships: MembershipRepository,
    private val users: UserRepository,
    private val posts: PostRepository,
    private val postService: PostService,
    private val notifications: NotificationRepository,
    private val messages: DirectMessageRepository,
    private val notify: NotifyService,
    private val access: Access,
    private val meetups: MeetupService,
) {
    private val random = SecureRandom()

    @Transactional(readOnly = true)
    fun myGroups(userId: Long): MyGroupsDto {
        val mine = memberships.findAllByUserIdAndStatusIn(userId, listOf(MemberStatus.ACTIVE, MemberStatus.PENDING))
        val dtos = groups.findAllById(mine.map { it.groupId }).map { g -> toDto(g, mine.first { it.groupId == g.id }, detail = false) }
        val (ended, active) = dtos.partition { it.ended }
        return MyGroupsDto(
            active.sortedWith(compareBy<GroupDto> { it.next?.eventAt == null }.thenBy { it.next?.eventAt }.thenByDescending { it.createdAt }),
            ended.sortedByDescending { it.endedAt },
        )
    }

    @Transactional
    fun create(userId: Long, req: GroupRequest): GroupDto {
        access.user(userId)
        val group = Group(
            name = cleanName(req.name),
            intro = req.intro?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
            capacity = if (req.board) null else cleanCapacity(req.capacity),
            autoEndAt = if (req.board) null else req.autoEndAt,
            approvalRequired = req.approvalRequired,
            inviteCode = newCode(),
            ownerId = userId,
            icon = req.icon?.let(::cleanIcon),
            board = req.board,
        )
        groups.save(group)
        val m = memberships.save(Membership(group.id, userId, Role.OWNER, MemberStatus.ACTIVE))
        return toDto(group, m, detail = true)
    }

    /** 게시판 방에서 소모임을 연다. 소모임도 하나의 모임방이고, 날짜를 정했으면 첫 일정 공지까지 같이 올린다. */
    @Transactional
    fun openMeetup(boardId: Long, userId: Long, req: MeetupRequest): GroupDto {
        access.member(boardId, userId)
        val board = access.group(boardId)
        if (board.board != true) throw BadRequestException("소모임은 게시판 방에서만 열 수 있어요.")
        if (req.eventAt != null && req.eventAt.toLocalDate().isBefore(nowKst().toLocalDate())) throw BadRequestException("지난 날짜로는 열 수 없어요.")
        val place = req.placeName?.trim()?.takeIf { it.isNotEmpty() }
        if (place != null && req.eventAt == null) throw BadRequestException("장소를 정하려면 날짜도 골라 주세요.")
        val group = groups.save(
            Group(
                name = cleanName(req.name),
                intro = req.intro?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                capacity = cleanCapacity(req.capacity),
                autoEndAt = null,
                approvalRequired = false,
                inviteCode = newCode(),
                ownerId = userId,
                boardId = boardId,
                shared = req.shared && board.linkId != null,
            ),
        )
        val m = memberships.save(Membership(group.id, userId, Role.OWNER, MemberStatus.ACTIVE))
        if (req.eventAt != null) {
            postService.create(
                group.id, userId,
                CreatePostRequest(
                    type = PostType.NOTICE, title = group.name, body = group.intro ?: "", eventAt = req.eventAt,
                    places = listOfNotNull(place?.let { PlaceDto(name = it) }), attendanceEnabled = true,
                ),
            )
        }
        return toDto(group, m, detail = true)
    }

    @Transactional(readOnly = true)
    fun get(groupId: Long, userId: Long): GroupDto {
        val m = access.member(groupId, userId)
        return toDto(access.group(groupId), m, detail = true)
    }

    @Transactional
    fun update(groupId: Long, userId: Long, req: GroupRequest): GroupDto {
        val m = access.owner(groupId, userId)
        val g = access.group(groupId)
        g.name = cleanName(req.name)
        g.intro = req.intro?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
        if (g.board != true) {
            g.capacity = cleanCapacity(req.capacity)
            g.autoEndAt = req.autoEndAt
        }
        if (g.boardId != null) req.shared?.let { on -> g.shared = on && access.group(g.boardId!!).linkId != null }
        g.approvalRequired = req.approvalRequired
        req.icon?.let { g.icon = cleanIcon(it) }
        return toDto(g, m, detail = true)
    }

    @Transactional
    fun markRead(groupId: Long, userId: Long) {
        access.member(groupId, userId).lastReadAt = Instant.now()
        notifications.findAllByUserIdAndReadFalse(userId)
            .filter { it.groupId == groupId && it.type == NotificationType.MENTION }
            .forEach { it.read = true }
    }

    @Transactional
    fun end(groupId: Long, userId: Long) {
        access.owner(groupId, userId)
        val g = access.group(groupId)
        if (g.board == true) throw BadRequestException("게시판 방은 종료가 없어요.")
        if (g.endedAt == null) g.endedAt = Instant.now()
    }

    @Transactional
    fun reopen(groupId: Long, userId: Long) {
        access.owner(groupId, userId)
        val g = access.group(groupId)
        g.endedAt = null
        if (g.autoEndAt?.isBefore(LocalDateTime.now(KST)) == true) g.autoEndAt = null
    }

    /** 방장이 모임을 지우면 글·사진 기록까지 모두 지운다. 게시판 방에서 연 소모임은 따로 남는다. 소모임은 게시판 방의 방장·부방장도 지울 수 있다. */
    @Transactional
    fun delete(groupId: Long, userId: Long) {
        val g = access.group(groupId)
        if (!access.canDelete(g, userId)) throw ForbiddenException("지울 수 있는 권한이 없어요.")
        remove(g)
    }

    /** 권한을 확인하지 않고 지운다. 부르는 쪽에서 먼저 확인해야 한다. */
    @Transactional
    fun remove(g: Group) {
        meetups.detachBoard(g)
        postService.deleteAllInGroup(g.id)
        notifications.deleteAllByGroupId(g.id)
        messages.deleteAllByGroupId(g.id)
        memberships.deleteAllByGroupId(g.id)
        groups.deleteById(g.id)
    }

    @Transactional
    fun leave(groupId: Long, userId: Long) {
        val m = memberships.findByGroupIdAndUserId(groupId, userId) ?: throw NotFoundException("모임 멤버가 아니에요.")
        if (m.role == Role.OWNER && m.status == MemberStatus.ACTIVE) {
            val next = access.activeMembers(groupId).filter { it.userId != userId }
                .sortedWith(compareBy<Membership> { it.role != Role.MANAGER }.thenBy { it.joinedAt })
                .firstOrNull()
                ?: throw BadRequestException("혼자 남은 모임은 나갈 수 없어요. 모임을 끝내거나 지워 주세요.")
            next.role = Role.OWNER
            meetups.unlink(access.group(groupId)) // 연결은 방장이 같은 방끼리만
            notify.notify(listOf(next.userId), NotificationType.ROLE, groupId, null, null, "${access.group(groupId).name} 모임의 방장이 됐어요.")
        }
        m.status = MemberStatus.LEFT
        m.role = Role.MEMBER
        postService.clearUpcomingAttendance(groupId, userId)
    }

    /** 탈퇴하는 사람을 모든 모임에서 뺀다. 방장이면 다음 사람에게 넘기고, 혼자 있던 모임은 지운다. */
    @Transactional
    fun leaveAll(userId: Long) {
        memberships.findAllByUserIdAndStatusIn(userId, listOf(MemberStatus.ACTIVE)).map { it.groupId }.forEach { id ->
            if (access.activeMembers(id).size > 1) leave(id, userId) else delete(id, userId)
        }
        memberships.deleteAllByUserId(userId)
    }

    // ---------- 초대 링크 ----------

    @Transactional(readOnly = true)
    fun invite(code: String, userId: Long?): GroupDto {
        val g = groups.findByInviteCode(code) ?: throw NotFoundException("초대 링크가 올바르지 않거나 만료됐어요.")
        val m = userId?.let { memberships.findByGroupIdAndUserId(g.id, it) }
        return toDto(g, m, detail = false).copy(inviteCode = null)
    }

    @Transactional
    fun join(code: String, userId: Long): JoinResult {
        val g = groups.findByInviteCode(code) ?: throw NotFoundException("초대 링크가 올바르지 않거나 만료됐어요.")
        return enter(g, userId)
    }

    /** 게시판에서 본 소모임에 들어간다. 그 소모임에만 들어가고 게시판 방 멤버가 되지는 않는다. */
    @Transactional
    fun joinMeetup(meetupId: Long, userId: Long): JoinResult = enter(meetups.visible(meetupId, userId), userId)

    private fun enter(g: Group, userId: Long): JoinResult {
        if (g.ended) throw ForbiddenException("끝난 모임이에요.")
        val user = access.user(userId)
        val existing = memberships.findByGroupIdAndUserId(g.id, userId)
        if (existing?.status == MemberStatus.ACTIVE) return JoinResult(g.id, MemberStatus.ACTIVE, false)
        if (existing?.status == MemberStatus.PENDING) return JoinResult(g.id, MemberStatus.PENDING, false)

        val status = if (g.approvalRequired) MemberStatus.PENDING else MemberStatus.ACTIVE
        val m = existing ?: Membership(g.id, userId, Role.MEMBER, status)
        m.status = status
        m.joinedAt = Instant.now()
        m.lastReadAt = Instant.now()
        m.fromGroupId = access.originBoard(g, userId)?.id
        memberships.save(m)

        if (status == MemberStatus.PENDING) {
            notify.notify(access.managerIds(g.id), NotificationType.JOIN_REQUEST, g.id, null, userId, "${m.nickname ?: user.name}님이 ${g.name} 모임에 들어오고 싶어 해요.")
            return JoinResult(g.id, status, false)
        }
        return JoinResult(g.id, status, autoAttend(g, userId))
    }

    /** 게시판 방은 들어와도 구경만 하고, 모임·소모임은 들어오면 다음 일정에 참석으로 체크한다. */
    private fun autoAttend(g: Group, userId: Long) = g.board != true && postService.autoAttend(g, userId)

    @Transactional
    fun rotateInvite(groupId: Long, userId: Long): GroupDto {
        val m = access.manager(groupId, userId)
        val g = access.group(groupId)
        g.inviteCode = newCode()
        return toDto(g, m, detail = true)
    }

    /** 이 모임에서만 쓰는 닉네임과 한 줄 소개를 정한다. 비운 것은 다시 기본 프로필을 쓴다. */
    @Transactional
    fun setProfile(groupId: Long, userId: Long, req: GroupProfileRequest): GroupDto {
        val m = access.member(groupId, userId)
        m.nickname = req.nickname?.takeIf { it.isNotBlank() }?.let(AuthService::cleanName)
        m.bio = req.bio?.let(AuthService::cleanBio)
        return toDto(access.group(groupId), m, detail = true)
    }

    // ---------- 멤버 관리 ----------

    @Transactional(readOnly = true)
    fun members(groupId: Long, userId: Long): MembersDto {
        val me = access.member(groupId, userId)
        val all = memberships.findAllByGroupId(groupId)
        val userMap = users.findAllById(all.map { it.userId }).associateBy { it.id }
        val rooms = access.roomNames(access.group(groupId), all)
        fun dto(m: Membership) = MemberDto(UserDto.of(userMap.getValue(m.userId), m), m.role, m.status, m.joinedAt, rooms[m.userId])
        val active = all.filter { it.status == MemberStatus.ACTIVE }
            .sortedWith(compareBy<Membership> { it.role.ordinal }.thenBy { it.joinedAt })
            .map(::dto)
        val pending = if (me.canManage) all.filter { it.status == MemberStatus.PENDING }.sortedBy { it.joinedAt }.map(::dto) else emptyList()
        return MembersDto(active, pending)
    }

    @Transactional
    fun approve(groupId: Long, userId: Long, targetId: Long, approve: Boolean) {
        access.manager(groupId, userId)
        val g = access.group(groupId)
        val m = memberships.findByGroupIdAndUserId(groupId, targetId)
        if (m == null || m.status != MemberStatus.PENDING) throw NotFoundException("승인 대기 중인 사람이 아니에요.")
        if (approve) {
            m.status = MemberStatus.ACTIVE
            m.joinedAt = Instant.now()
            m.lastReadAt = Instant.now()
            val attending = if (!g.ended) autoAttend(g, targetId) else false
            val extra = if (attending) " 다음 일정에 참석으로 체크했어요." else ""
            notify.notify(listOf(targetId), NotificationType.APPROVED, groupId, null, userId, "${g.name} 모임에 들어왔어요.$extra")
        } else {
            m.status = MemberStatus.LEFT
            notify.notify(listOf(targetId), NotificationType.REJECTED, groupId, null, userId, "${g.name} 모임 입장이 거절됐어요.")
        }
    }

    @Transactional
    fun setRole(groupId: Long, userId: Long, targetId: Long, role: Role) {
        access.owner(groupId, userId)
        if (targetId == userId) throw BadRequestException("내 역할은 바꿀 수 없어요.")
        val m = access.member(groupId, targetId)
        when (role) {
            Role.OWNER -> {
                access.member(groupId, userId).role = Role.MANAGER
                m.role = Role.OWNER
                meetups.unlink(access.group(groupId)) // 연결은 방장이 같은 방끼리만
                notify.notify(listOf(targetId), NotificationType.ROLE, groupId, null, userId, "${access.group(groupId).name} 모임의 방장이 됐어요.")
            }
            Role.MANAGER -> {
                m.role = Role.MANAGER
                notify.notify(listOf(targetId), NotificationType.ROLE, groupId, null, userId, "${access.group(groupId).name} 모임의 부방장이 됐어요.")
            }
            Role.MEMBER -> m.role = Role.MEMBER
        }
    }

    @Transactional
    fun kick(groupId: Long, userId: Long, targetId: Long) {
        val me = access.manager(groupId, userId)
        val m = access.member(groupId, targetId)
        if (m.role == Role.OWNER || (m.role == Role.MANAGER && me.role != Role.OWNER)) throw ForbiddenException()
        m.status = MemberStatus.LEFT
        m.role = Role.MEMBER
        postService.clearUpcomingAttendance(groupId, targetId)
    }

    // ---------- 내부 ----------

    private fun toDto(g: Group, m: Membership?, detail: Boolean): GroupDto {
        val active = m?.status == MemberStatus.ACTIVE
        val schedule = postService.currentSchedule(g.id)
        val next = schedule?.let {
            ScheduleDto(
                it.id, it.title, it.eventAt, postService.firstPlace(it.id)?.name,
                postService.goingCount(it.id), m?.let { mm -> postService.myAttendance(it.id, mm.userId) }, it.attendanceEnabled,
            )
        }
        val canManage = m?.canManage == true
        val home = g.boardId?.let { groups.findById(it).orElse(null) } ?: g.takeIf { it.board == true }
        val notices = if (!detail) null else posts.findAllByGroupIdAndTypeAndArchivedOrderByIdDesc(g.id, PostType.NOTICE, false)
            .filter { it.pinned && !it.isPast(nowKst().toLocalDate()) }
            .sortedWith(compareByDescending<com.moim.post.Post> { it.isSchedule }.thenByDescending { it.id })
            .map { NoticeBriefDto(it.id, it.title, it.eventAt, postService.firstPlace(it.id)?.name, if (it.attendanceEnabled) postService.goingCount(it.id) else null) }
        return GroupDto(
            id = g.id,
            name = g.name,
            icon = g.icon,
            intro = g.intro,
            owner = currentOwnerId(g).let { UserDto.of(access.user(it), memberships.findByGroupIdAndUserId(g.id, it)) },
            myRole = if (active) m.role else null,
            myStatus = m?.status,
            myNickname = m?.nickname,
            myBio = m?.bio,
            ended = g.ended,
            endedAt = g.endedAt?.atZone(KST)?.toLocalDateTime() ?: g.autoEndAt?.takeIf { g.ended },
            memberCount = memberships.countByGroupIdAndStatus(g.id, MemberStatus.ACTIVE),
            capacity = g.capacity,
            approvalRequired = g.approvalRequired,
            autoEndAt = g.autoEndAt,
            next = next,
            newPosts = if (active) posts.countByGroupIdAndCreatedAtAfterAndAuthorIdNot(g.id, m.lastReadAt, m.userId) else 0,
            pendingCount = if (canManage) memberships.countByGroupIdAndStatus(g.id, MemberStatus.PENDING) else 0,
            mentioned = active && notifications.existsByUserIdAndGroupIdAndTypeAndReadFalse(m.userId, g.id, NotificationType.MENTION),
            inviteCode = if (active) g.inviteCode else null,
            notices = notices,
            createdAt = g.createdAt,
            board = g.board == true,
            meetupCount = if (active && g.board == true) meetups.countOpen(g) else 0,
            boardName = if (g.boardId != null) home?.name else null,
            shared = g.shared == true,
            linkedRooms = if (active && home != null) access.linkedBoards(home).map { it.name } else emptyList(),
        )
    }

    private fun currentOwnerId(g: Group): Long =
        access.activeMembers(g.id).firstOrNull { it.role == Role.OWNER }?.userId ?: g.ownerId

    private fun cleanName(name: String): String {
        val n = name.trim()
        if (n.isEmpty()) throw BadRequestException("모임 이름을 적어 주세요.")
        if (n.length > 40) throw BadRequestException("모임 이름은 40자까지 쓸 수 있어요.")
        return n
    }

    private fun cleanIcon(icon: String): String? {
        val i = icon.trim()
        if (i.isEmpty()) return null
        val photo = i.length <= 200 && i.startsWith("/uploads/") && !i.contains("..")
        val emoji = i.length <= 16 && i.none { it.code < 128 || it.isLetterOrDigit() || it.isWhitespace() }
        if (!photo && !emoji) throw BadRequestException("모임 아이콘이 올바르지 않아요.")
        return i
    }

    private fun cleanCapacity(capacity: Int?): Int? {
        if (capacity == null) return null
        if (capacity < 2 || capacity > 100) throw BadRequestException("정원은 2명부터 100명까지 정할 수 있어요.")
        return capacity
    }

    private fun newCode(): String {
        val chars = "abcdefghijkmnpqrstuvwxyz23456789"
        while (true) {
            val code = (1..8).map { chars[random.nextInt(chars.length)] }.joinToString("")
            if (groups.findByInviteCode(code) == null) return code
        }
    }
}
