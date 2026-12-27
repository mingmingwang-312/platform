package com.moim.kakao

import com.moim.auth.LoginUser
import com.moim.common.BadRequestException
import com.moim.common.ForbiddenException
import com.moim.common.NotFoundException
import com.moim.group.Access
import com.moim.post.Post
import com.moim.post.PostMentionRepository
import com.moim.post.PostRepository
import com.moim.post.PostType
import com.moim.user.UserDto
import org.springframework.stereotype.Service
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.format.DateTimeFormatter
import java.util.Locale

/** mentioned: 이 글에서 태그한 사람인지. */
data class KakaoFriendDto(val user: UserDto, val mentioned: Boolean)
data class KakaoPostRequest(val userIds: List<Long> = emptyList())

/** 내가 쓴 공지·글을 모임의 카톡 친구에게 골라 보내기. */
@RestController
@RequestMapping("/api/posts/{postId}/kakao")
class KakaoPostController(private val service: KakaoPostService) {

    @GetMapping
    fun friends(@LoginUser userId: Long, @PathVariable postId: Long) = service.friends(postId, userId)

    @PostMapping
    fun send(@LoginUser userId: Long, @PathVariable postId: Long, @RequestBody req: KakaoPostRequest) =
        service.send(postId, userId, req.userIds)
}

@Service
class KakaoPostService(
    private val posts: PostRepository,
    private val mentions: PostMentionRepository,
    private val access: Access,
    private val kakaoMessage: KakaoMessageService,
) {
    /** 이 글을 카톡으로 보낼 수 있는 모임 사람들. 태그한 사람이 먼저 나온다. */
    fun friends(postId: Long, userId: Long): List<KakaoFriendDto> {
        val post = myPost(postId, userId)
        val members = access.activeMembers(post.groupId).associateBy { it.userId }
        return kakaoMessage.reachableFriends(userId)
            .mapNotNull { u -> members[u.id]?.let { u.copy(name = it.nickname ?: u.name, bio = it.bio ?: u.bio) } }
            .map { KakaoFriendDto(it, mentions.existsByPostIdAndUserId(post.id, it.id)) }
            .sortedWith(compareByDescending<KakaoFriendDto> { it.mentioned }.thenBy { it.user.name })
    }

    fun send(postId: Long, userId: Long, userIds: List<Long>): KakaoSendOutcome {
        val post = myPost(postId, userId)
        val members = access.activeMembers(post.groupId).map { it.userId }.toSet()
        val receivers = userIds.toSet().intersect(members) - userId
        if (receivers.isEmpty()) throw BadRequestException("카톡을 받을 친구를 골라 주세요.")
        val path = if (post.type == PostType.NOTICE) "/g/${post.groupId}/notice/${post.id}" else "/p/${post.id}"
        // 게시글은 태그한 사람과 아닌 사람에게 가는 문구가 다르다.
        val outcomes = receivers.partition { post.type != PostType.NOTICE && mentions.existsByPostIdAndUserId(post.id, it) }
            .toList().zip(listOf(true, false)).filter { it.first.isNotEmpty() }
            .map { (ids, mentioned) -> kakaoMessage.send(userId, ids, access.group(post.groupId).name, text(post, mentioned), path) }
        val outcome = KakaoSendOutcome(outcomes.sumOf { it.sent }, outcomes.firstNotNullOfOrNull { it.error })
        if (outcome.sent == 0) throw BadRequestException(outcome.error ?: "카카오톡 메시지를 보내지 못했어요.")
        return outcome
    }

    private fun myPost(postId: Long, userId: Long): Post {
        val post = posts.findById(postId).orElseThrow { NotFoundException("글을 찾을 수 없어요.") }
        access.member(post.groupId, userId)
        if (post.authorId != userId) throw ForbiddenException("내가 쓴 글만 카톡으로 보낼 수 있어요.")
        return post
    }

    private fun text(post: Post, mentioned: Boolean): String {
        val event = post.eventAt?.format(EVENT_FORMAT)?.let { "일정: $it" }
        if (post.type == PostType.NOTICE) {
            return listOfNotNull("공지: ${post.title}", event).joinToString("\n")
        }
        val preview = listOfNotNull(post.title, post.body).joinToString(" ").replace(Regex("\\s+"), " ").trim().ifEmpty { "사진" }
        return listOfNotNull((if (mentioned) "글에서 회원님을 태그했어요: " else "새 글: ") + preview.take(PREVIEW), event).joinToString("\n")
    }

    companion object {
        private const val PREVIEW = 80
        private val EVENT_FORMAT = DateTimeFormatter.ofPattern("M월 d일(E) a h:mm", Locale.KOREAN)
    }
}
