package com.snapfeed.common

import com.snapfeed.post.Comment
import com.snapfeed.user.User
import java.time.Instant

data class UserSummary(
    val id: Long,
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
) {
    companion object {
        fun of(user: User) = UserSummary(user.id!!, user.username, user.displayName, user.avatarPath)
    }
}

data class PostResponse(
    val id: Long,
    val author: UserSummary,
    val content: String,
    val imageUrls: List<String>,
    val likeCount: Long,
    val commentCount: Long,
    val likedByMe: Boolean,
    val createdAt: Instant,
)

data class PostPage(val posts: List<PostResponse>, val nextCursor: Long?)

data class CommentResponse(
    val id: Long,
    val author: UserSummary,
    val content: String,
    val createdAt: Instant,
) {
    companion object {
        fun of(comment: Comment) =
            CommentResponse(comment.id!!, UserSummary.of(comment.author), comment.content, comment.createdAt)
    }
}

data class LikeResponse(val liked: Boolean, val likeCount: Long)
