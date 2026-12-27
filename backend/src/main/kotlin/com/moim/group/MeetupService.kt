package com.moim.group

import com.moim.common.BadRequestException
import com.moim.common.ForbiddenException
import com.moim.common.NotFoundException
import com.moim.nowKst
import com.moim.post.PostService
import com.moim.user.UserDto
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.LocalDateTime
import java.util.UUID

data class MeetupRequest(
    val name: String = "",
    val intro: String? = null,
    val eventAt: LocalDateTime? = null,
    val placeName: String? = null,
    val capacity: Int? = null,
    /** 연결된 방에도 올리기. */
    val shared: Boolean = false,
)

/** 게시판에 보이는 소모임. 참여하지 않은 사람도 보므로 글·명단·계좌·초대 링크는 넣지 않는다. */
data class MeetupDto(
    val id: Long,
    val name: String,
    val icon: String?,
    val intro: String?,
    val host: UserDto,
    val eventAt: LocalDateTime?,
    val placeName: String?,
    /** 참석 체크를 받으면 참석 인원, 아니면 멤버 수. */
    val going: Long,
    val capacity: Int?,
    val approvalRequired: Boolean,
    /** 내가 다른 방 사람으로 보고 있으면 소모임을 연 방 이름. */
    val fromRoom: String?,
    val boardName: String,
    val myStatus: MemberStatus?,
    val mine: Boolean,
    val canDelete: Boolean,
    /** 끝났거나 날짜가 지난 소모임. */
    val past: Boolean,
    val ended: Boolean,
    val createdAt: Instant,
)

data class LinkRequest(val groupIds: List<Long> = emptyList())
data class LinkRoomDto(val id: Long, val name: String, val icon: String?, val memberCount: Long, val linkId: String?)

/** 게시판 방의 소모임 목록과 방끼리의 연결. */
@Service
class MeetupService(
    private val groups: GroupRepository,
    private val memberships: MembershipRepository,
    private val postService: PostService,
    private val access: Access,
) {
    /** 우리 방에서 연 소모임 + 연결된 방에서 '연결된 방에도 올리기'로 연 소모임. 최신순. */
    @Transactional(readOnly = true)
    fun list(boardId: Long, userId: Long): List<MeetupDto> {
        access.member(boardId, userId)
        return onBoard(access.group(boardId)).sortedByDescending { it.id }.map { toDto(it, boardId, userId) }
    }

    @Transactional(readOnly = true)
    fun countOpen(board: Group): Int = onBoard(board).count { !isPast(it) }

    @Transactional(readOnly = true)
    fun get(meetupId: Long, userId: Long): MeetupDto {
        val g = visible(meetupId, userId)
        return toDto(g, access.originBoard(g, userId)?.id ?: g.boardId, userId)
    }

    /** 볼 수 있는 소모임만 돌려준다. 볼 수 없으면 있는지도 알려 주지 않는다. */
    fun visible(meetupId: Long, userId: Long): Group {
        val g = groups.findById(meetupId).orElse(null)
        val boardId = g?.boardId
        val ok = boardId != null &&
            (access.isActive(boardId, userId) || access.isActive(g.id, userId) || access.originBoard(g, userId) != null)
        if (!ok) throw NotFoundException("소모임을 찾을 수 없어요.")
        return g
    }

    // ---------- 방 연결 ----------

    /** 내가 방장인 게시판 방들. */
    @Transactional(readOnly = true)
    fun myBoards(userId: Long): List<LinkRoomDto> = ownedBoards(userId).map {
        LinkRoomDto(it.id, it.name, it.icon, memberships.countByGroupIdAndStatus(it.id, MemberStatus.ACTIVE), it.linkId)
    }

    /** linkId가 null이면 새 연결을 만들고, 있으면 그 연결에 들어갈 방을 통째로 바꾼다. */
    @Transactional
    fun link(userId: Long, linkId: String?, groupIds: List<Long>): List<LinkRoomDto> {
        val mine = ownedBoards(userId)
        val before = if (linkId == null) emptyList() else mine.filter { it.linkId == linkId }
        if (linkId != null && before.isEmpty()) throw NotFoundException("연결을 찾을 수 없어요.")
        val picked = groupIds.toSet().map { id -> mine.firstOrNull { it.id == id } ?: throw ForbiddenException("내가 방장인 게시판 방만 연결할 수 있어요.") }
        if (picked.size < 2) throw BadRequestException("두 방 이상 골라야 연결돼요.")
        picked.firstOrNull { it.linkId != null && it.linkId != linkId }?.let { throw BadRequestException("${it.name}은(는) 이미 다른 방과 연결돼 있어요.") }
        before.filter { it !in picked }.forEach(::clearLink)
        val id = linkId ?: UUID.randomUUID().toString()
        picked.forEach { it.linkId = id }
        return myBoards(userId)
    }

    @Transactional
    fun deleteLink(userId: Long, linkId: String): List<LinkRoomDto> {
        val rooms = ownedBoards(userId).filter { it.linkId == linkId }
        if (rooms.isEmpty()) throw NotFoundException("연결을 찾을 수 없어요.")
        rooms.forEach(::clearLink)
        return myBoards(userId)
    }

    /** 이 방을 연결에서 뺀다. 한 방만 남으면 그 방의 연결도 푼다. */
    @Transactional
    fun unlink(board: Group) {
        val rest = access.linkedBoards(board)
        clearLink(board)
        if (rest.size == 1) clearLink(rest.first())
    }

    /** 게시판 방을 지우기 전에 연결을 풀고, 연 소모임은 혼자 있는 모임으로 남긴다. */
    @Transactional
    fun detachBoard(board: Group) {
        if (board.board != true) return
        unlink(board)
        groups.findAllByBoardId(board.id).forEach { it.boardId = null }
    }

    /** 연결을 풀면 공유도 끈다. 나중에 다른 방과 연결했을 때 예전 소모임이 저절로 보이지 않게 한다. */
    private fun clearLink(board: Group) {
        if (board.linkId == null) return
        board.linkId = null
        groups.findAllByBoardId(board.id).forEach { it.shared = false }
    }

    private fun ownedBoards(userId: Long): List<Group> =
        groups.findAllById(
            memberships.findAllByUserIdAndStatusIn(userId, listOf(MemberStatus.ACTIVE)).filter { it.role == Role.OWNER }.map { it.groupId },
        ).filter { it.board == true }.sortedBy { it.id }

    // ---------- 내부 ----------

    private fun onBoard(board: Group): List<Group> {
        val linked = access.linkedBoards(board).map { it.id }
        return groups.findAllByBoardId(board.id) + if (linked.isEmpty()) emptyList() else groups.findAllByBoardIdInAndSharedTrue(linked)
    }

    private fun isPast(g: Group): Boolean =
        g.ended || postService.currentSchedule(g.id)?.eventAt?.toLocalDate()?.isBefore(nowKst().toLocalDate()) == true

    private fun toDto(g: Group, seenFrom: Long?, userId: Long): MeetupDto {
        val schedule = postService.currentSchedule(g.id)
        val me = memberships.findByGroupIdAndUserId(g.id, userId)
        val hostId = access.activeMembers(g.id).firstOrNull { it.role == Role.OWNER }?.userId ?: g.ownerId
        val boardName = access.group(g.boardId!!).name
        return MeetupDto(
            id = g.id,
            name = g.name,
            icon = g.icon,
            intro = g.intro,
            host = UserDto.of(access.user(hostId), memberships.findByGroupIdAndUserId(g.id, hostId)),
            eventAt = schedule?.eventAt,
            placeName = schedule?.let { postService.firstPlace(it.id)?.name },
            going = if (schedule?.attendanceEnabled == true) postService.goingCount(schedule.id)
            else memberships.countByGroupIdAndStatus(g.id, MemberStatus.ACTIVE),
            capacity = g.capacity,
            approvalRequired = g.approvalRequired,
            fromRoom = if (seenFrom != g.boardId) boardName else null,
            boardName = boardName,
            myStatus = me?.status,
            mine = hostId == userId,
            canDelete = access.canDelete(g, userId),
            past = isPast(g),
            ended = g.ended,
            createdAt = g.createdAt,
        )
    }
}
