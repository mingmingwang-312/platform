package com.snapfeed.post

import com.snapfeed.auth.LoginUser
import com.snapfeed.common.CommentResponse
import com.snapfeed.common.LikeResponse
import com.snapfeed.common.PostPage
import com.snapfeed.common.PostResponse
import jakarta.validation.constraints.NotBlank
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

data class UpdatePostRequest(val content: String)
data class CommentRequest(@field:NotBlank(message = "댓글 내용을 입력해 주세요.") val content: String)

@RestController
@RequestMapping("/api")
@Validated
class PostController(private val postService: PostService) {

    /** scope=all(전체) 또는 following(팔로잉 + 내 글). cursor는 이전 응답의 nextCursor. */
    @GetMapping("/posts")
    fun feed(
        @RequestParam(defaultValue = "all") scope: String,
        @RequestParam(required = false) cursor: Long?,
        @RequestParam(defaultValue = "10") size: Int,
        @LoginUser userId: Long?,
    ): PostPage = postService.feed(scope, cursor, size, userId)

    @GetMapping("/posts/{id}")
    fun get(@PathVariable id: Long, @LoginUser userId: Long?): PostResponse = postService.get(id, userId)

    @PostMapping("/posts", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @RequestParam(required = false) content: String?,
        @RequestPart(name = "images", required = false) images: List<MultipartFile>?,
        @LoginUser userId: Long,
    ): PostResponse = postService.create(userId, content, images.orEmpty())

    @PatchMapping("/posts/{id}")
    fun update(@PathVariable id: Long, @RequestBody request: UpdatePostRequest, @LoginUser userId: Long): PostResponse =
        postService.update(id, userId, request.content)

    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: Long, @LoginUser userId: Long) = postService.delete(id, userId)

    @PostMapping("/posts/{id}/like")
    fun like(@PathVariable id: Long, @LoginUser userId: Long): LikeResponse = postService.like(id, userId)

    @DeleteMapping("/posts/{id}/like")
    fun unlike(@PathVariable id: Long, @LoginUser userId: Long): LikeResponse = postService.unlike(id, userId)

    @GetMapping("/posts/{id}/comments")
    fun comments(@PathVariable id: Long): List<CommentResponse> = postService.comments(id)

    @PostMapping("/posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    fun addComment(
        @PathVariable id: Long,
        @Validated @RequestBody request: CommentRequest,
        @LoginUser userId: Long,
    ): CommentResponse = postService.addComment(id, userId, request.content)

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteComment(@PathVariable id: Long, @LoginUser userId: Long) = postService.deleteComment(id, userId)
}
