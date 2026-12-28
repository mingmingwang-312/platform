package com.moim.admin

import com.moim.auth.LoginUser
import com.moim.common.ForbiddenException
import com.moim.config.MoimProperties
import com.moim.group.Access
import com.moim.group.GroupRepository
import com.moim.group.GroupService
import com.moim.group.MemberStatus
import com.moim.group.MembershipRepository
import com.moim.group.Role
import com.moim.post.ImageStorage
import com.moim.post.PostImageRepository
import com.moim.post.PostRepository
import com.moim.user.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.Instant

/** 관리자가 보는 방 요약. 글·댓글·명단·초대 링크처럼 방 안의 내용은 넣지 않는다. */
data class AdminGroupDto(
    val id: Long,
    val name: String,
    val icon: String?,
    val intro: String?,
    val ownerName: String,
    val memberCount: Long,
    val postCount: Long,
    val board: Boolean,
    /** 소모임이면 연 게시판 방. */
    val boardId: Long?,
    val boardName: String?,
    val ended: Boolean,
    val createdAt: Instant,
)

/** 서비스 관리자. 관리자는 서버 환경변수 ADMIN_USER_IDS에 적힌 계정 번호로만 정하고, 화면이나 API로는 바꿀 수 없다. */
@Service
class AdminService(
    properties: MoimProperties,
    private val groups: GroupRepository,
    private val memberships: MembershipRepository,
    private val users: UserRepository,
    private val posts: PostRepository,
    private val postImages: PostImageRepository,
    private val storage: ImageStorage,
    private val access: Access,
    private val groupService: GroupService,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val adminIds: Set<Long> = properties.adminUserIds.mapNotNull { it.trim().toLongOrNull() }.toSet()

    fun isAdmin(userId: Long) = userId in adminIds

    private fun requireAdmin(userId: Long) {
        if (!isAdmin(userId)) throw ForbiddenException("관리자만 할 수 있어요.")
    }

    /** 모든 방. 최근에 만든 순서. */
    @Transactional(readOnly = true)
    fun groups(userId: Long): List<AdminGroupDto> {
        requireAdmin(userId)
        val all = groups.findAll().sortedByDescending { it.id }
        val names = all.associate { it.id to it.name }
        val active = memberships.findAllByStatus(MemberStatus.ACTIVE).groupBy { it.groupId }
        val postCounts = posts.countByGroup().associate { it.groupId to it.total }
        val ownerIds = all.associate { g -> g.id to (active[g.id]?.firstOrNull { it.role == Role.OWNER }?.userId ?: g.ownerId) }
        val userNames = users.findAllById(ownerIds.values.toSet()).associate { it.id to it.name }
        return all.map { g ->
            AdminGroupDto(
                id = g.id,
                name = g.name,
                icon = g.icon,
                intro = g.intro,
                ownerName = userNames[ownerIds[g.id]] ?: "알 수 없음",
                memberCount = active[g.id]?.size?.toLong() ?: 0,
                postCount = postCounts[g.id] ?: 0,
                board = g.board == true,
                boardId = g.boardId,
                boardName = g.boardId?.let(names::get),
                ended = g.ended,
                createdAt = g.createdAt,
            )
        }
    }

    /** 방을 글·댓글까지 지우고, 그 방에 올린 사진 파일도 지운다. 다른 곳에서 쓰는 사진은 남긴다. */
    @Transactional
    fun delete(groupId: Long, userId: Long) {
        requireAdmin(userId)
        val group = access.group(groupId)
        val photos = postImages.findAllByPostIdIn(posts.findAllByGroupId(groupId).map { it.id }).map { it.url } + listOfNotNull(group.icon)
        groupService.remove(group)
        photos.toSet()
            .filter { it.startsWith("/uploads/") && !postImages.existsByUrl(it) && !groups.existsByIcon(it) }
            .forEach(storage::delete)
        log.info("관리자(계정 {})가 방 {}을(를) 지웠습니다.", userId, groupId)
    }
}

@RestController
@RequestMapping("/api/admin")
class AdminController(private val service: AdminService) {

    /** 관리자 메뉴를 보여 줄지 정할 때 쓴다. */
    @GetMapping("/me")
    fun me(@LoginUser userId: Long) = mapOf("admin" to service.isAdmin(userId))

    @GetMapping("/groups")
    fun groups(@LoginUser userId: Long) = service.groups(userId)

    @DeleteMapping("/groups/{groupId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@LoginUser userId: Long, @PathVariable groupId: Long) = service.delete(groupId, userId)
}
