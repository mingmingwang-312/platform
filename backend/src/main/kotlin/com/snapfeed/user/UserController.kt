package com.snapfeed.user

import com.snapfeed.auth.LoginUser
import com.snapfeed.common.PostPage
import com.snapfeed.common.UserSummary
import com.snapfeed.post.PostService
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

@RestController
@RequestMapping("/api/users")
class UserController(
    private val userService: UserService,
    private val postService: PostService,
) {

    @GetMapping
    fun search(@RequestParam(defaultValue = "") q: String): List<UserSummary> = userService.search(q)

    @GetMapping("/{username}")
    fun profile(@PathVariable username: String, @LoginUser userId: Long?): ProfileResponse =
        userService.profile(username, userId)

    @GetMapping("/{username}/posts")
    fun posts(
        @PathVariable username: String,
        @RequestParam(required = false) cursor: Long?,
        @RequestParam(defaultValue = "12") size: Int,
        @LoginUser userId: Long?,
    ): PostPage = postService.userPosts(username.lowercase(), cursor, size, userId)

    /** multipart/form-data: displayName, bio, avatar(파일) 중 바꿀 항목만 보낸다. */
    @PatchMapping("/me")
    fun updateMe(
        @RequestParam(required = false) displayName: String?,
        @RequestParam(required = false) bio: String?,
        @RequestPart(name = "avatar", required = false) avatar: MultipartFile?,
        @LoginUser userId: Long,
    ): ProfileResponse = userService.updateProfile(userId, displayName, bio, avatar)

    @PostMapping("/{username}/follow")
    fun follow(@PathVariable username: String, @LoginUser userId: Long): FollowResponse =
        userService.follow(username, userId)

    @DeleteMapping("/{username}/follow")
    fun unfollow(@PathVariable username: String, @LoginUser userId: Long): FollowResponse =
        userService.unfollow(username, userId)
}
