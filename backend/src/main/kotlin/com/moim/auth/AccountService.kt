package com.moim.auth

import com.moim.common.BadRequestException
import com.moim.common.ConflictException
import com.moim.common.NotFoundException
import com.moim.group.GroupService
import com.moim.kakao.KakaoMessageLinkRepository
import com.moim.notify.DirectMessageRepository
import com.moim.notify.NotificationRepository
import com.moim.post.PostService
import com.moim.push.PushSubscriptionRepository
import com.moim.user.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/** 카카오로 로그인한 사람은 카카오를 한 번 더 거쳐 받은 인가 코드를 보낸다. 게스트는 비워 둔다. */
data class WithdrawRequest(val code: String? = null, val redirectUri: String? = null)

@RestController
@RequestMapping("/api/me/withdraw")
class AccountController(private val service: AccountService) {
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun withdraw(@LoginUser userId: Long, @RequestBody req: WithdrawRequest) = service.withdraw(userId, req.code, req.redirectUri)
}

/** 회원 탈퇴. 되돌릴 수 없고, 이 사람에 대한 기록을 바로 모두 지운다. */
@Service
class AccountService(
    private val users: UserRepository,
    private val groups: GroupService,
    private val posts: PostService,
    private val notifications: NotificationRepository,
    private val messages: DirectMessageRepository,
    private val pushes: PushSubscriptionRepository,
    private val kakaoLinks: KakaoMessageLinkRepository,
    private val tokens: AuthTokenRepository,
    private val handoffs: LoginHandoffRepository,
    private val kakao: KakaoClient,
) {
    @Transactional
    fun withdraw(userId: Long, code: String?, redirectUri: String?) {
        val user = users.findById(userId).orElseThrow { NotFoundException("사용자를 찾을 수 없어요.") }
        // 카카오 로그인 토큰은 보관하지 않으므로, 연결을 끊으려면 지금 새로 받아야 한다. 본인 확인도 겸한다.
        val accessToken = user.kakaoId?.let { kakaoId ->
            if (code == null || redirectUri == null) throw BadRequestException("카카오로 한 번 더 확인해 주세요.")
            val (issued, profile) = kakao.authorize(code, redirectUri)
            if (profile.id != kakaoId) throw ConflictException("Gruping에 연결한 카카오 계정과 달라요. 같은 계정으로 확인해 주세요.")
            issued.accessToken
        }

        groups.leaveAll(userId)
        posts.deleteAllByUser(userId)
        notifications.deleteAllByUserIdOrActorId(userId, userId)
        messages.deleteAllBySenderIdOrReceiverId(userId, userId)
        pushes.deleteAllByUserId(userId)
        kakaoLinks.deleteById(userId)
        tokens.deleteAllByUserId(userId)
        handoffs.deleteAllByUserId(userId)
        users.delete(user)
        users.flush()

        // 마지막에 끊는다. 실패하면 위에서 지운 것도 모두 되돌아가서 다시 시도할 수 있다.
        try {
            accessToken?.let(kakao::unlink)
        } catch (e: KakaoApiException) {
            throw BadRequestException("카카오 연결을 끊지 못해서 탈퇴하지 않았어요. 잠시 뒤 다시 해 주세요.")
        }
    }
}
