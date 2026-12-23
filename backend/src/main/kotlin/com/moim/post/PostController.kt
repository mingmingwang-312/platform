package com.moim.post

import com.moim.auth.LoginUser
import com.moim.common.BadRequestException
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import java.time.LocalDate

@RestController
@RequestMapping("/api")
class PostController(private val service: PostService, private val storage: ImageStorage) {

    @PostMapping("/uploads")
    @ResponseStatus(HttpStatus.CREATED)
    fun upload(@LoginUser userId: Long, @RequestParam("images") files: List<MultipartFile>): Map<String, List<String>> {
        if (files.size > 10) throw BadRequestException("사진은 10장까지 올릴 수 있어요.")
        return mapOf("urls" to files.map(storage::store))
    }

    @GetMapping("/groups/{groupId}/posts")
    fun feed(@LoginUser userId: Long, @PathVariable groupId: Long, @RequestParam(required = false) filter: String?) =
        service.feed(groupId, userId, filter)

    @GetMapping("/groups/{groupId}/notices")
    fun notices(@LoginUser userId: Long, @PathVariable groupId: Long, @RequestParam(defaultValue = "false") archived: Boolean) =
        service.notices(groupId, userId, archived)

    @PostMapping("/groups/{groupId}/posts")
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@LoginUser userId: Long, @PathVariable groupId: Long, @RequestBody req: CreatePostRequest) =
        service.create(groupId, userId, req)

    @GetMapping("/posts/{postId}")
    fun get(@LoginUser userId: Long, @PathVariable postId: Long) = service.get(postId, userId)

    @PatchMapping("/posts/{postId}")
    fun update(@LoginUser userId: Long, @PathVariable postId: Long, @RequestBody req: UpdatePostRequest) =
        service.update(postId, userId, req)

    @DeleteMapping("/posts/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@LoginUser userId: Long, @PathVariable postId: Long) = service.delete(postId, userId)

    @PostMapping("/posts/{postId}/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun like(@LoginUser userId: Long, @PathVariable postId: Long) = service.like(postId, userId, true)

    @DeleteMapping("/posts/{postId}/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun unlike(@LoginUser userId: Long, @PathVariable postId: Long) = service.like(postId, userId, false)

    @GetMapping("/posts/{postId}/comments")
    fun comments(@LoginUser userId: Long, @PathVariable postId: Long) = service.comments(postId, userId)

    @PostMapping("/posts/{postId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    fun addComment(@LoginUser userId: Long, @PathVariable postId: Long, @RequestBody req: CommentRequest) =
        service.addComment(postId, userId, req.body, req.parentId)

    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteComment(@LoginUser userId: Long, @PathVariable commentId: Long) = service.deleteComment(commentId, userId)

    @PutMapping("/posts/{postId}/vote")
    fun vote(@LoginUser userId: Long, @PathVariable postId: Long, @RequestBody req: VoteRequest) =
        service.vote(postId, userId, req.optionId)

    @DeleteMapping("/posts/{postId}/vote")
    fun unvote(@LoginUser userId: Long, @PathVariable postId: Long) = service.vote(postId, userId, null)

    @PutMapping("/posts/{postId}/attendance")
    fun attend(@LoginUser userId: Long, @PathVariable postId: Long, @RequestBody req: AttendanceRequest) =
        service.setAttendance(postId, userId, req.status)

    /** 내가 데려오는 사람 이름을 통째로 바꾼다. */
    @PutMapping("/posts/{postId}/companions")
    fun companions(@LoginUser userId: Long, @PathVariable postId: Long, @RequestBody req: CompanionsRequest) =
        service.setCompanions(postId, userId, req.names)

    @PutMapping("/posts/{postId}/fee")
    fun feeSent(@LoginUser userId: Long, @PathVariable postId: Long, @RequestBody req: FeeSentRequest) =
        service.setFeeSent(postId, userId, req.sent)

    @PutMapping("/posts/{postId}/attendance/{memberId}/fee")
    fun feeConfirm(@LoginUser userId: Long, @PathVariable postId: Long, @PathVariable memberId: Long, @RequestBody req: FeeConfirmRequest) =
        service.confirmFee(postId, userId, memberId, req.confirmed)

    /** 내 모임들의 일정. to는 포함하지 않는다. */
    @GetMapping("/calendar")
    fun calendar(@LoginUser userId: Long, @RequestParam from: LocalDate, @RequestParam to: LocalDate) =
        service.calendar(userId, from, to)

    @GetMapping("/posts/{postId}/attendance")
    fun attendance(@LoginUser userId: Long, @PathVariable postId: Long) = service.attendanceList(postId, userId)
}
