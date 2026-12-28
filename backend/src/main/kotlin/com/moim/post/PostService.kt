package com.moim.post

import com.moim.common.BadRequestException
import com.moim.common.ConflictException
import com.moim.common.ForbiddenException
import com.moim.common.NotFoundException
import com.moim.group.Access
import com.moim.group.Group
import com.moim.group.GroupRepository
import com.moim.group.MemberStatus
import com.moim.group.Membership
import com.moim.notify.NotificationType
import com.moim.notify.NotifyService
import com.moim.nowKst
import com.moim.user.UserDto
import com.moim.user.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.net.URI
import java.time.Instant
import java.time.LocalDate

private const val MAX_COMPANIONS = 10
private const val MAX_FEE = 1_000_000

@Service
class PostService(
    private val posts: PostRepository,
    private val images: PostImageRepository,
    private val places: PostPlaceRepository,
    private val options: PollOptionRepository,
    private val votes: PollVoteRepository,
    private val attendances: AttendanceRepository,
    private val companions: CompanionRepository,
    private val comments: CommentRepository,
    private val likes: PostLikeRepository,
    private val mentions: PostMentionRepository,
    private val users: UserRepository,
    private val access: Access,
    private val notify: NotifyService,
    private val storage: ImageStorage,
    private val groups: GroupRepository,
) {

    // ---------- 읽기 ----------

    /** 모임 피드: 공지·게시글·투표를 모두 최신순으로. filter: notice(공지만), post(게시글만). */
    @Transactional(readOnly = true)
    fun feed(groupId: Long, userId: Long, filter: String?): List<PostDto> {
        val me = access.member(groupId, userId)
        val group = access.group(groupId)
        val types = when (filter) {
            "notice" -> listOf(PostType.NOTICE)
            "post" -> listOf(PostType.POST, PostType.POLL)
            else -> listOf(PostType.POST, PostType.POLL, PostType.NOTICE)
        }
        var list = posts.findAllByGroupIdAndTypeInOrderByIdDesc(groupId, types)
        when (filter) {
            "photo" -> list = list.filter { images.findAllByPostIdOrderByOrd(it.id).isNotEmpty() }
            "poll" -> list = list.filter { options.findAllByPostIdOrderByOrd(it.id).isNotEmpty() }
            "mention" -> list = list.filter { mentions.existsByPostIdAndUserId(it.id, userId) }
        }
        val members = access.membershipMap(groupId)
        return list.map { toDto(it, group, me, members) }
    }

    @Transactional(readOnly = true)
    fun notices(groupId: Long, userId: Long, archived: Boolean): List<PostDto> {
        val me = access.member(groupId, userId)
        val group = access.group(groupId)
        val members = access.membershipMap(groupId)
        val list = posts.findAllByGroupIdAndTypeAndArchivedOrderByIdDesc(groupId, PostType.NOTICE, archived)
        val sorted = if (archived) list else list.sortedWith(compareByDescending<Post> { it.pinned }.thenByDescending { it.isSchedule }.thenByDescending { it.id })
        return sorted.map { toDto(it, group, me, members) }
    }

    @Transactional(readOnly = true)
    fun get(postId: Long, userId: Long): PostDto {
        val post = find(postId)
        val me = access.member(post.groupId, userId)
        return toDto(post, access.group(post.groupId), me, access.membershipMap(post.groupId))
    }

    /** 지금 참석 체크를 받는 일정 공지(가장 최근 것). */
    @Transactional(readOnly = true)
    fun currentSchedule(groupId: Long): Post? =
        posts.findAllByGroupIdAndTypeAndArchivedOrderByIdDesc(groupId, PostType.NOTICE, false).firstOrNull { it.isSchedule }

    @Transactional(readOnly = true)
    fun firstPlace(postId: Long): PostPlace? = places.findAllByPostIdOrderByOrd(postId).firstOrNull()

    /** 참석 인원. 동반인도 센다. */
    @Transactional(readOnly = true)
    fun goingCount(postId: Long): Long =
        attendances.countByPostIdAndStatus(postId, AttendanceStatus.GOING) + companions.countByPostId(postId)

    @Transactional(readOnly = true)
    fun myAttendance(postId: Long, userId: Long): AttendanceStatus? = attendances.findByPostIdAndUserId(postId, userId)?.status

    // ---------- 쓰기 ----------

    @Transactional
    fun create(groupId: Long, userId: Long, req: CreatePostRequest): PostDto {
        val me = access.member(groupId, userId)
        val group = access.group(groupId)
        access.open(group)
        if (req.type != PostType.POST && !me.canManage) throw ForbiddenException("공지와 투표는 방장·부방장만 올릴 수 있어요.")

        val title = req.title?.trim()?.takeIf { it.isNotEmpty() }
        val body = req.body.trim()
        if (title != null && title.length > 100) throw BadRequestException("제목은 100자까지 쓸 수 있어요.")
        if (body.length > 4000) throw BadRequestException("내용은 4000자까지 쓸 수 있어요.")
        if (req.imageUrls.size > 10) throw BadRequestException("사진은 10장까지 올릴 수 있어요.")
        req.imageUrls.forEach { if (!it.startsWith("/uploads/") || it.contains("..")) throw BadRequestException("사진 주소가 올바르지 않아요.") }
        val pollOptions = req.pollOptions.map { it.trim() }.filter { it.isNotEmpty() }
        val placeList = cleanPlaces(req.places)

        when (req.type) {
            PostType.POST -> if (body.isEmpty() && req.imageUrls.isEmpty() && pollOptions.isEmpty()) throw BadRequestException("내용이나 사진을 넣어 주세요.")
            PostType.NOTICE -> if (title == null) throw BadRequestException("공지 제목을 적어 주세요.")
            PostType.POLL -> {
                if (title == null) throw BadRequestException("투표 질문을 적어 주세요.")
                if (pollOptions.size < 2) throw BadRequestException("선택지를 두 개 이상 적어 주세요.")
            }
        }
        if (pollOptions.size == 1) throw BadRequestException("투표 선택지를 두 개 이상 적어 주세요.")
        if (pollOptions.size > 10) throw BadRequestException("투표 선택지는 10개까지 만들 수 있어요.")

        val isNotice = req.type == PostType.NOTICE
        val schedule = req.type != PostType.POLL && req.eventAt != null
        if (isNotice && schedule && req.archivePrevious) {
            posts.findAllByGroupIdAndTypeAndArchivedOrderByIdDesc(groupId, PostType.NOTICE, false)
                .filter { it.isSchedule }
                .forEach { it.archived = true; it.pinned = false }
        }

        val post = posts.save(
            Post(
                groupId = groupId,
                authorId = userId,
                type = req.type,
                title = title,
                body = body,
                eventAt = if (schedule) req.eventAt else null,
                attendanceEnabled = schedule && req.attendanceEnabled,
                pinned = isNotice && req.pinned,
                pollDeadline = if (pollOptions.isNotEmpty()) req.pollDeadline else null,
                companionsAllowed = schedule && req.attendanceEnabled && req.companionsAllowed,
            ).also { if (it.attendanceEnabled) req.fee?.let { fee -> applyFee(it, fee) } },
        )
        images.saveAll(req.imageUrls.mapIndexed { i, url -> PostImage(post.id, url, i) })
        savePlaces(post.id, placeList)
        options.saveAll(pollOptions.mapIndexed { i, text -> PollOption(post.id, i, text.take(100)) })

        // 일정을 올린 사람은 참석으로 체크해 둔다.
        if (post.attendanceEnabled) attendances.save(Attendance(post.id, userId, AttendanceStatus.GOING))

        val authorName = access.displayName(groupId, userId)
        val mentioned = saveMentions(post, listOfNotNull(title, body).joinToString(" "))
        if (mentioned.isNotEmpty()) {
            notify.notify(mentioned, NotificationType.MENTION, groupId, post.id, userId, "${authorName}님이 글에서 회원님을 태그했어요: ${preview(title ?: body)}")
        }
        if (isNotice && req.notifyAll) {
            val others = access.activeMembers(groupId).map { it.userId } - mentioned.toSet()
            notify.notify(others, NotificationType.NOTICE, groupId, post.id, userId, "새 공지: ${title}")
        }
        return toDto(post, group, me, access.membershipMap(groupId))
    }

    @Transactional
    fun update(postId: Long, userId: Long, req: UpdatePostRequest): PostDto {
        val post = find(postId)
        val me = access.member(post.groupId, userId)
        // 게시글은 쓴 사람만 고친다. 방장·부방장은 남의 게시글을 지울 수만 있다.
        if (if (post.type == PostType.NOTICE) !canEdit(post, me) else post.authorId != userId) throw ForbiddenException()
        val before = noticeSnapshot(post)
        val eventBefore = eventSnapshot(post)
        req.title?.let { post.title = it.trim().takeIf(String::isNotEmpty) ?: throw BadRequestException("제목을 적어 주세요.") }
        req.body?.let { post.body = it.trim().take(4000) }
        if (post.type == PostType.POST && post.body.isEmpty() && images.findAllByPostIdOrderByOrd(postId).isEmpty() && options.findAllByPostIdOrderByOrd(postId).isEmpty()) {
            throw BadRequestException("내용이나 사진을 넣어 주세요.")
        }
        if (post.type != PostType.POLL) {
            if (req.clearEvent) {
                post.eventAt = null
                post.attendanceEnabled = false
            }
            req.eventAt?.let { post.eventAt = it }
            req.attendanceEnabled?.let { post.attendanceEnabled = it && post.eventAt != null }
            req.companionsAllowed?.let { post.companionsAllowed = it }
            if (req.clearFee) clearFee(post)
            req.fee?.let { applyFee(post, it) }
            req.places?.let {
                places.deleteAllByPostId(post.id)
                places.flush()
                savePlaces(post.id, cleanPlaces(it))
            }
        }
        if (post.type == PostType.POST && eventBefore[0] != null && eventSnapshot(post) != eventBefore) {
            val going = attendances.findAllByPostId(postId).filter { it.status == AttendanceStatus.GOING }.map { it.userId }
            val active = access.activeMembers(post.groupId).map { it.userId }.toSet()
            val what = if (post.eventAt == null) "일정을 뺐어요" else "일정을 바꿨어요"
            notify.notify(going.filter(active::contains), NotificationType.MENTION, post.groupId, post.id, userId,
                "${access.displayName(post.groupId, userId)}님이 참석하는 글의 $what: ${eventTitle(post)}")
        }
        if (post.type == PostType.NOTICE) {
            req.pinned?.let { post.pinned = it }
            // 내용·일정·장소가 실제로 바뀌었을 때만 멤버에게 알린다(고정만 바꾼 경우 등은 조용히).
            if (req.notifyAll && noticeSnapshot(post) != before) {
                val others = access.activeMembers(post.groupId).map { it.userId }
                notify.notify(others, NotificationType.NOTICE, post.groupId, post.id, userId, "공지가 수정됐어요: ${post.title}")
            }
        }
        return toDto(post, access.group(post.groupId), me, access.membershipMap(post.groupId))
    }

    private fun noticeSnapshot(post: Post): List<Any?>? =
        if (post.type != PostType.NOTICE) null
        else listOf(post.title, post.body) + eventSnapshot(post)

    /** 일정·회비·장소. 첫 값은 일정 날짜다. */
    private fun eventSnapshot(post: Post): List<Any?> = listOf(
        post.eventAt, post.feeAmount, post.feeBank, post.feeAccount, post.feeHolder, post.feePayLink,
        places.findAllByPostIdOrderByOrd(post.id).map { listOf(it.label, it.name, it.address, it.time, it.memo) },
    )

    /** 제목이 없는 게시글은 내용 앞부분을 일정 이름으로 쓴다. */
    private fun eventTitle(post: Post): String = post.title ?: preview(post.body).ifBlank { "모임 일정" }

    @Transactional
    fun delete(postId: Long, userId: Long) {
        val post = find(postId)
        val me = access.member(post.groupId, userId)
        if (!canEdit(post, me)) throw ForbiddenException()
        deleteCascade(post)
    }

    /** 모임의 글과 사진을 아이콘 사진까지 모두 지운다. */
    @Transactional
    fun deleteAllInGroup(groupId: Long) {
        posts.findAllByGroupId(groupId).forEach(::deleteCascade)
        val group = access.group(groupId)
        val icon = group.icon ?: return
        group.icon = null
        deleteUnusedImages(listOf(icon))
    }

    /** 탈퇴하는 사람이 남긴 것을 모두 지운다: 쓴 글(사진·댓글까지), 댓글(답글까지), 참석·동반인·투표·좋아요·태그. */
    @Transactional
    fun deleteAllByUser(userId: Long) {
        posts.findAllByAuthorId(userId).forEach(::deleteCascade)
        val mine = comments.findAllByAuthorId(userId)
        mine.filter { it.parentId == null }.forEach { comments.deleteAllByParentId(it.id) }
        comments.deleteAll(comments.findAllByAuthorId(userId))
        companions.deleteAllByUserId(userId)
        attendances.deleteAllByUserId(userId)
        votes.deleteAllByUserId(userId)
        likes.deleteAllByUserId(userId)
        mentions.deleteAllByUserId(userId)
    }

    /** 다른 글이나 모임 아이콘에서 쓰지 않는 사진만 파일까지 지운다. */
    private fun deleteUnusedImages(urls: Collection<String>) = urls.toSet()
        .filter { it.startsWith("/uploads/") && !images.existsByUrl(it) && !groups.existsByIcon(it) }
        .forEach(storage::delete)

    private fun deleteCascade(post: Post) {
        val urls = images.findAllByPostIdOrderByOrd(post.id).map { it.url }
        images.deleteAllByPostId(post.id)
        deleteUnusedImages(urls)
        places.deleteAllByPostId(post.id)
        votes.deleteAllByPostId(post.id)
        options.deleteAllByPostId(post.id)
        companions.deleteAllByPostId(post.id)
        attendances.deleteAllByPostId(post.id)
        comments.deleteAllByPostId(post.id)
        likes.deleteAllByPostId(post.id)
        mentions.deleteAllByPostId(post.id)
        posts.delete(post)
    }

    // ---------- 좋아요, 댓글, 투표 ----------

    @Transactional
    fun like(postId: Long, userId: Long, on: Boolean) {
        val post = find(postId)
        access.member(post.groupId, userId)
        val exists = likes.existsByPostIdAndUserId(postId, userId)
        if (on && !exists) likes.save(PostLike(postId, userId))
        if (!on && exists) likes.deleteByPostIdAndUserId(postId, userId)
    }

    /** 댓글 목록: 원 댓글 순서대로, 대댓글은 각 원 댓글의 replies 안에. */
    @Transactional(readOnly = true)
    fun comments(postId: Long, userId: Long): List<CommentDto> {
        val post = find(postId)
        val me = access.member(post.groupId, userId)
        val members = access.membershipMap(post.groupId)
        val all = comments.findAllByPostIdOrderById(postId)
        val byParent = all.filter { it.parentId != null }.groupBy { it.parentId }
        return all.filter { it.parentId == null }.map { c ->
            toCommentDto(c, me, members).copy(replies = byParent[c.id].orEmpty().map { toCommentDto(it, me, members) })
        }
    }

    @Transactional
    fun addComment(postId: Long, userId: Long, body: String, parentId: Long? = null): CommentDto {
        val post = find(postId)
        val me = access.member(post.groupId, userId)
        access.open(access.group(post.groupId))
        val text = body.trim()
        if (text.isEmpty()) throw BadRequestException("댓글을 적어 주세요.")
        if (text.length > 1000) throw BadRequestException("댓글은 1000자까지 쓸 수 있어요.")
        val target = parentId?.let { pid ->
            comments.findById(pid).orElse(null)?.takeIf { it.postId == postId } ?: throw NotFoundException("답글을 달 댓글을 찾을 수 없어요.")
        }
        val parent = target?.let { t -> t.parentId?.let { comments.findById(it).orElse(null) } ?: t }
        val saved = comments.save(Comment(postId, userId, text, parentId = parent?.id))
        val authorName = access.displayName(post.groupId, userId)
        val mentioned = findMentions(post.groupId, userId, text)
        if (mentioned.isNotEmpty()) {
            notify.notify(mentioned, NotificationType.MENTION, post.groupId, post.id, userId, "${authorName}님이 댓글에서 회원님을 태그했어요: ${preview(text)}")
        }
        if (target != null && target.authorId != userId && target.authorId !in mentioned) {
            notify.notify(listOf(target.authorId), NotificationType.MENTION, post.groupId, post.id, userId, "${authorName}님이 회원님 댓글에 답글을 달았어요: ${preview(text)}")
        }
        return toCommentDto(saved, me, access.membershipMap(post.groupId))
    }

    @Transactional
    fun deleteComment(commentId: Long, userId: Long) {
        val c = comments.findById(commentId).orElseThrow { NotFoundException("댓글을 찾을 수 없어요.") }
        val post = find(c.postId)
        val me = access.member(post.groupId, userId)
        if (c.authorId != userId && !me.canManage) throw ForbiddenException()
        comments.deleteAllByParentId(c.id)
        comments.delete(c)
    }

    @Transactional
    fun vote(postId: Long, userId: Long, optionId: Long?): PostDto {
        val post = find(postId)
        val me = access.member(post.groupId, userId)
        val group = access.group(post.groupId)
        access.open(group)
        if (post.pollDeadline?.isBefore(nowKst()) == true) throw BadRequestException("투표가 마감됐어요.")
        val existing = votes.findByPostIdAndUserId(postId, userId)
        if (optionId == null) {
            existing?.let(votes::delete)
        } else {
            if (options.findAllByPostIdOrderByOrd(postId).none { it.id == optionId }) throw BadRequestException("없는 선택지예요.")
            if (existing != null) existing.optionId = optionId else votes.save(PollVote(postId, optionId, userId))
        }
        return toDto(post, group, me, access.membershipMap(post.groupId))
    }

    // ---------- 참석 ----------

    @Transactional
    fun setAttendance(postId: Long, userId: Long, status: AttendanceStatus?): PostDto {
        val post = find(postId)
        val me = access.member(post.groupId, userId)
        val group = access.group(post.groupId)
        access.open(group)
        requireAttendanceOpen(post)
        val existing = attendances.findByPostIdAndUserId(postId, userId)
        if (status == AttendanceStatus.GOING && existing?.status != AttendanceStatus.GOING) {
            val cap = capacityOf(post, group)
            if (cap != null && goingCount(postId) >= cap) throw ConflictException("정원이 다 찼어요.")
        }
        if (status == null && (existing?.feeConfirmedCount ?: 0) > 0) {
            throw ConflictException("입금이 확인된 회비가 있어요. 못 오게 됐다면 '못 가요'를 눌러 주세요.")
        }
        if (status != AttendanceStatus.GOING) {
            companions.deleteAllByPostIdAndUserId(postId, userId)
            existing?.let { it.feeSentCount = it.feeConfirmedCount } // 확인된 회비 기록은 남긴다
        }
        when {
            status == null -> existing?.let(attendances::delete)
            existing != null -> { existing.status = status; existing.updatedAt = Instant.now() }
            else -> attendances.save(Attendance(postId, userId, status))
        }
        return toDto(post, group, me, access.membershipMap(post.groupId))
    }

    /** 초대 링크로 들어오면 지금 일정에 참석으로 체크한다(자리가 있을 때). */
    @Transactional
    fun autoAttend(group: Group, userId: Long): Boolean {
        val schedule = currentSchedule(group.id) ?: return false
        if (!schedule.attendanceEnabled) return false
        if (attendances.findByPostIdAndUserId(schedule.id, userId) != null) return false
        val cap = group.capacity
        if (cap != null && goingCount(schedule.id) >= cap) return false
        attendances.save(Attendance(schedule.id, userId, AttendanceStatus.GOING))
        return true
    }

    /** 모임을 나가면 아직 지나지 않은 일정의 참석 체크를 지운다. */
    @Transactional
    fun clearUpcomingAttendance(groupId: Long, userId: Long) {
        val upcoming = posts.findAllByGroupIdAndTypeAndEventAtGreaterThanEqual(groupId, PostType.POST, nowKst().toLocalDate().atStartOfDay())
        (listOfNotNull(currentSchedule(groupId)) + upcoming).forEach { s ->
            companions.deleteAllByPostIdAndUserId(s.id, userId)
            attendances.findByPostIdAndUserId(s.id, userId)?.let(attendances::delete)
        }
    }

    /** 같이 오는 사람을 바꾼다. 받지 않게 바뀐 뒤에도 빼는 것은 할 수 있다. */
    @Transactional
    fun setCompanions(postId: Long, userId: Long, names: List<String>): PostDto {
        val post = find(postId)
        val me = access.member(post.groupId, userId)
        val group = access.group(post.groupId)
        access.open(group)
        requireAttendanceOpen(post)
        if (attendances.findByPostIdAndUserId(postId, userId)?.status != AttendanceStatus.GOING) throw BadRequestException("먼저 참석해요를 눌러 주세요.")
        val clean = names.map { it.trim() }.filter { it.isNotEmpty() }
        if (clean.any { it.length > 20 }) throw BadRequestException("이름은 20자까지 쓸 수 있어요.")
        if (clean.size > MAX_COMPANIONS) throw BadRequestException("같이 오는 사람은 ${MAX_COMPANIONS}명까지 적을 수 있어요.")
        val added = clean.size - companions.findAllByPostIdAndUserIdOrderByOrd(postId, userId).size
        if (added > 0) {
            if (post.companionsAllowed != true) throw BadRequestException("동반인을 받지 않는 일정이에요.")
            val cap = capacityOf(post, group)
            if (cap != null && goingCount(postId) + added > cap) throw ConflictException("남은 자리가 모자라요.")
        }
        companions.deleteAllByPostIdAndUserId(postId, userId)
        companions.flush()
        companions.saveAllAndFlush(clean.mapIndexed { i, name -> Companion(postId, userId, i, name) })
        return toDto(post, group, me, access.membershipMap(post.groupId))
    }

    // ---------- 회비 ----------

    /** 송금 완료를 누르거나 취소한다. 실제 입금 여부는 관리하는 사람이 확인한다. 일정이 지난 뒤에도 할 수 있다. */
    @Transactional
    fun setFeeSent(postId: Long, userId: Long, sent: Boolean): PostDto {
        val post = find(postId)
        val me = access.member(post.groupId, userId)
        val a = goingWithFee(post, userId)
        a.feeSentCount = if (sent) peopleOf(postId, userId) else a.feeConfirmedCount
        return toDto(post, access.group(post.groupId), me, access.membershipMap(post.groupId))
    }

    /** 관리하는 사람이 입금을 확인하거나 확인을 되돌린다. */
    @Transactional
    fun confirmFee(postId: Long, userId: Long, memberId: Long, confirmed: Boolean): AttendanceListDto {
        val post = find(postId)
        if (!manages(post, access.member(post.groupId, userId))) throw ForbiddenException(if (post.type == PostType.NOTICE) "방장·부방장만 할 수 있어요." else "글쓴이와 방장·부방장만 할 수 있어요.")
        if (confirmed) {
            goingWithFee(post, memberId).feeConfirmedCount = peopleOf(postId, memberId)
        } else {
            // 못 가게 된 사람의 입금 기록도 돌려준 뒤 지울 수 있다.
            attendances.findByPostIdAndUserId(postId, memberId)?.let {
                it.feeConfirmedCount = null
                if (it.status != AttendanceStatus.GOING) it.feeSentCount = null
            }
        }
        return attendanceList(postId, userId)
    }

    private fun goingWithFee(post: Post, userId: Long): Attendance {
        if (post.feeAmount == null) throw BadRequestException("회비를 받지 않는 일정이에요.")
        return attendances.findByPostIdAndUserId(post.id, userId)?.takeIf { it.status == AttendanceStatus.GOING }
            ?: throw BadRequestException("참석하는 사람만 회비를 낼 수 있어요.")
    }

    private fun peopleOf(postId: Long, userId: Long) = 1 + companions.findAllByPostIdAndUserIdOrderByOrd(postId, userId).size

    /** 못 가는 사람은 이미 확인된 회비가 있을 때만 보여 준다. */
    private fun memberFee(post: Post, a: Attendance, companionCount: Int): MemberFeeDto? {
        val fee = post.feeAmount?.toLong() ?: return null
        val confirmed = a.feeConfirmedCount ?: 0
        if (a.status != AttendanceStatus.GOING) return if (confirmed > 0) MemberFeeDto(confirmed, fee * confirmed, FeeStatus.CONFIRMED) else null
        val people = 1 + companionCount
        return when {
            confirmed >= people -> MemberFeeDto(confirmed, fee * confirmed, FeeStatus.CONFIRMED)
            (a.feeSentCount ?: 0) >= people -> MemberFeeDto(people - confirmed, fee * (people - confirmed), FeeStatus.SENT)
            else -> MemberFeeDto(people - confirmed, fee * (people - confirmed), FeeStatus.WAITING)
        }
    }

    private fun clearFee(post: Post) {
        post.feeAmount = null
        post.feeBank = null
        post.feeAccount = null
        post.feeHolder = null
        post.feePayLink = null
    }

    private fun applyFee(post: Post, req: FeeRequest) {
        if (!post.attendanceEnabled) throw BadRequestException("회비는 참석 체크를 받는 일정에만 넣을 수 있어요.")
        if (req.amount !in 1..MAX_FEE) throw BadRequestException("1인 회비는 1원부터 100만 원까지 적을 수 있어요.")
        fun clean(s: String?, max: Int) = s?.trim()?.take(max)?.takeIf(String::isNotEmpty)
        val link = req.payLink?.trim()?.takeIf(String::isNotEmpty)
        if (link != null && !isKakaoLink(link)) throw BadRequestException("카카오페이 송금 링크가 아니에요.")
        val account = clean(req.account, 40)
        if (account == null && link == null) throw BadRequestException("회비를 받을 계좌번호를 적어 주세요.")
        post.feeAmount = req.amount
        post.feeBank = clean(req.bank, 20)
        post.feeAccount = account
        post.feeHolder = clean(req.holder, 20)
        post.feePayLink = link
    }

    /** 멤버를 다른 사이트로 보내지 않게 카카오 주소만 받는다. */
    private fun isKakaoLink(link: String): Boolean {
        if (link.length > 300) return false
        val uri = runCatching { URI(link) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) && uri.userInfo == null &&
            (host == "kakaopay.com" || host.endsWith(".kakaopay.com") || host.endsWith(".kakao.com") || host == "kko.to")
    }

    // ---------- 달력 ----------

    /** 내 모임들의 일정(공지와 게시글)을 날짜순으로. 지난 일정도 보여 준다. */
    @Transactional(readOnly = true)
    fun calendar(userId: Long, from: LocalDate, to: LocalDate): List<CalendarEventDto> {
        if (!to.isAfter(from) || from.plusDays(62).isBefore(to)) throw BadRequestException("기간이 올바르지 않아요.")
        val groups = access.myGroups(userId).associateBy { it.id }
        if (groups.isEmpty()) return emptyList()
        return posts.findAllByGroupIdInAndEventAtGreaterThanEqualAndEventAtLessThanOrderByEventAt(
            groups.keys, from.atStartOfDay(), to.atStartOfDay(),
        ).map { p ->
            CalendarEventDto(
                p.id, p.type, p.groupId, groups.getValue(p.groupId).name, eventTitle(p), p.eventAt!!, firstPlace(p.id)?.name,
                p.attendanceEnabled, if (p.attendanceEnabled) goingCount(p.id) else 0, myAttendance(p.id, userId),
            )
        }
    }

    @Transactional(readOnly = true)
    fun attendanceList(postId: Long, userId: Long): AttendanceListDto {
        val post = find(postId)
        val me = access.member(post.groupId, userId)
        val group = access.group(post.groupId)
        val manages = manages(post, me)
        val members = access.membershipMap(post.groupId)
        val all = attendances.findAllByPostId(postId).sortedBy { it.updatedAt }
        val userMap = users.findAllById(all.map { it.userId }).associateBy { it.id }
        val rooms = access.roomNames(group, members.values)
        val byOwner = companions.findAllByPostIdOrderByOrd(postId).groupBy { it.userId }
        val dtos = all.mapNotNull { a ->
            val user = userMap[a.userId] ?: return@mapNotNull null
            val names = byOwner[a.userId].orEmpty().map(Companion::name)
            AttendeeDto(
                UserDto.of(user, members[a.userId]), members.activeRole(a.userId), a.status,
                names.size,
                if (manages || a.userId == userId) names else emptyList(),
                if (manages) memberFee(post, a, names.size) else null,
                rooms[a.userId],
            )
        }
        val goingCount = goingCount(postId)
        return AttendanceListDto(
            dtos.filter { it.status == AttendanceStatus.GOING },
            dtos.filter { it.status == AttendanceStatus.NOT_GOING },
            goingCount,
            capacityOf(post, group),
            post.feeAmount?.takeIf { manages }?.let { fee ->
                FeeTotalDto(fee, all.sumOf { it.feeConfirmedCount ?: 0 } * fee.toLong(), goingCount * fee)
            },
        )
    }

    // ---------- 내부 ----------

    private fun find(postId: Long) = posts.findById(postId).orElseThrow { NotFoundException("글을 찾을 수 없어요.") }

    private fun canEdit(post: Post, me: Membership) = post.authorId == me.userId || me.canManage

    /** 동반인 이름과 회비를 볼 수 있는 사람: 방장·부방장, 게시글이면 모임을 연 글쓴이도. */
    private fun manages(post: Post, me: Membership) = me.canManage || (post.type != PostType.NOTICE && post.authorId == me.userId)

    /** 모임 정원은 일정 공지에만 적용한다. 멤버가 게시글로 여는 일정에는 정원이 없다. */
    private fun capacityOf(post: Post, group: Group) = group.capacity.takeIf { post.type == PostType.NOTICE }

    private fun requireAttendanceOpen(post: Post) {
        if (!post.takesAttendance(nowKst().toLocalDate())) throw BadRequestException("지금은 참석 체크를 받지 않아요.")
    }

    private fun authorDto(userId: Long, members: Map<Long, Membership>) =
        AuthorDto(UserDto.of(access.user(userId), members[userId]), members.activeRole(userId))

    private fun Map<Long, Membership>.activeRole(userId: Long) = this[userId]?.takeIf { it.status == MemberStatus.ACTIVE }?.role

    private fun preview(text: String) = text.replace('\n', ' ').let { if (it.length > 40) it.take(40) + "…" else it }

    private fun cleanPlaces(list: List<PlaceDto>): List<PlaceDto> {
        val cleaned = list.filter { it.name.isNotBlank() }.map {
            PlaceDto(
                it.label?.trim()?.take(20)?.takeIf(String::isNotEmpty),
                it.name.trim().take(100),
                it.address?.trim()?.take(200)?.takeIf(String::isNotEmpty),
                it.time?.trim()?.take(50)?.takeIf(String::isNotEmpty),
                it.memo?.trim()?.take(200)?.takeIf(String::isNotEmpty),
            )
        }
        if (cleaned.size > 5) throw BadRequestException("장소는 5곳까지 붙일 수 있어요.")
        return cleaned
    }

    private fun savePlaces(postId: Long, list: List<PlaceDto>) =
        places.saveAll(list.mapIndexed { i, p -> PostPlace(postId, i, p.label, p.name, p.address, p.time, p.memo) })

    /** 본문의 @이름 을 모임 멤버와 맞춰 본다. @모두 는 모든 멤버. */
    private fun findMentions(groupId: Long, authorId: Long, text: String): List<Long> {
        if (!text.contains('@')) return emptyList()
        val members = access.activeMembers(groupId).filter { it.userId != authorId }
        if (text.contains("@모두")) return members.map { it.userId }
        val names = users.findAllById(members.map { it.userId })
        val nicknames = members.associate { it.userId to it.nickname }
        return names.filter { text.contains("@${nicknames[it.id] ?: it.name}") }.map { it.id }
    }

    private fun saveMentions(post: Post, text: String): List<Long> {
        val ids = findMentions(post.groupId, post.authorId, text)
        mentions.saveAll(ids.map { PostMention(post.id, it) })
        return ids
    }

    private fun toCommentDto(c: Comment, me: Membership, members: Map<Long, Membership>) = CommentDto(
        c.id, authorDto(c.authorId, members), c.body, c.createdAt,
        c.authorId == me.userId || me.canManage, c.parentId,
    )

    private fun toDto(p: Post, group: Group, me: Membership, members: Map<Long, Membership>): PostDto {
        val opts = options.findAllByPostIdOrderByOrd(p.id)
        val poll = if (opts.isEmpty()) null else {
            val all = votes.findAllByPostId(p.id)
            PollDto(
                opts.map { o -> PollOptionDto(o.id, o.text, all.count { it.optionId == o.id }) },
                all.size,
                all.firstOrNull { it.userId == me.userId }?.optionId,
                p.pollDeadline,
                group.ended || p.pollDeadline?.isBefore(nowKst()) == true,
            )
        }
        val mine = if (p.attendanceEnabled) attendances.findByPostIdAndUserId(p.id, me.userId) else null
        val myCompanions = if (mine == null) emptyList() else companions.findAllByPostIdAndUserIdOrderByOrd(p.id, me.userId).map { it.name }
        val attendance = if (!p.attendanceEnabled) null else AttendanceSummaryDto(
            goingCount(p.id),
            attendances.countByPostIdAndStatus(p.id, AttendanceStatus.NOT_GOING),
            capacityOf(p, group),
            mine?.status,
            p.takesAttendance(nowKst().toLocalDate()) && !group.ended,
            p.companionsAllowed == true,
            myCompanions,
            manages(p, me),
        )
        val fee = p.feeAmount?.takeIf { p.attendanceEnabled }?.let {
            FeeDto(it, p.feeBank, p.feeAccount, p.feeHolder, p.feePayLink, mine?.let { a -> memberFee(p, a, myCompanions.size) })
        }
        return PostDto(
            id = p.id,
            groupId = p.groupId,
            type = p.type,
            author = authorDto(p.authorId, members),
            title = p.title,
            body = p.body,
            images = images.findAllByPostIdOrderByOrd(p.id).map { it.url },
            places = places.findAllByPostIdOrderByOrd(p.id).map { PlaceDto(it.label, it.name, it.address, it.time, it.memo) },
            poll = poll,
            eventAt = p.eventAt,
            attendance = attendance,
            fee = fee,
            pinned = p.pinned,
            archived = p.archived,
            likeCount = likes.countByPostId(p.id),
            liked = likes.existsByPostIdAndUserId(p.id, me.userId),
            commentCount = comments.countByPostId(p.id),
            mentionsMe = mentions.existsByPostIdAndUserId(p.id, me.userId),
            canEdit = canEdit(p, me),
            createdAt = p.createdAt,
        )
    }
}
