package com.snapfeed.post

import com.snapfeed.common.BadRequestException
import com.snapfeed.common.CommentResponse
import com.snapfeed.common.ForbiddenException
import com.snapfeed.common.LikeResponse
import com.snapfeed.common.NotFoundException
import com.snapfeed.common.PostPage
import com.snapfeed.common.PostResponse
import com.snapfeed.common.UserSummary
import com.snapfeed.user.FollowRepository
import com.snapfeed.user.UserRepository
import org.springframework.data.domain.PageRequest
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile

@Service
class PostService(
    private val postRepository: PostRepository,
    private val likeRepository: PostLikeRepository,
    private val commentRepository: CommentRepository,
    private val userRepository: UserRepository,
    private val followRepository: FollowRepository,
    private val imageStorage: ImageStorage,
) {

    @Transactional(readOnly = true)
    fun feed(scope: String, cursor: Long?, size: Int, viewerId: Long?): PostPage {
        val limit = size.coerceIn(1, 30)
        val pageable = PageRequest.of(0, limit + 1)
        val posts = when (scope) {
            "following" -> {
                val me = viewerId ?: return PostPage(emptyList(), null)
                val authorIds = followRepository.findFolloweeIds(me) + me
                postRepository.findPageByAuthors(authorIds, cursor, pageable)
            }
            else -> postRepository.findPage(cursor, pageable)
        }
        return toPage(posts, limit, viewerId)
    }

    @Transactional(readOnly = true)
    fun userPosts(username: String, cursor: Long?, size: Int, viewerId: Long?): PostPage {
        val user = userRepository.findByUsername(username) ?: throw NotFoundException("사용자를 찾을 수 없습니다.")
        val limit = size.coerceIn(1, 30)
        val posts = postRepository.findPageByAuthors(listOf(user.id!!), cursor, PageRequest.of(0, limit + 1))
        return toPage(posts, limit, viewerId)
    }

    @Transactional(readOnly = true)
    fun get(postId: Long, viewerId: Long?): PostResponse {
        val post = postRepository.findWithAuthor(postId) ?: throw NotFoundException("게시글을 찾을 수 없습니다.")
        return toResponses(listOf(post), viewerId).first()
    }

    @Transactional
    fun create(authorId: Long, content: String?, images: List<MultipartFile>): PostResponse {
        val text = content?.trim().orEmpty()
        val files = images.filter { !it.isEmpty }
        if (text.isEmpty() && files.isEmpty()) throw BadRequestException("내용이나 사진 중 하나는 있어야 합니다.")
        if (text.length > 2000) throw BadRequestException("내용은 2000자 이하로 입력해 주세요.")
        if (files.size > MAX_IMAGES) throw BadRequestException("사진은 최대 ${MAX_IMAGES}장까지 올릴 수 있습니다.")

        val author = userRepository.findByIdOrNull(authorId) ?: throw NotFoundException("사용자를 찾을 수 없습니다.")
        val stored = mutableListOf<String>()
        try {
            files.forEach { stored += imageStorage.store(it) }
            val post = postRepository.save(Post(author = author, content = text, imagePaths = stored.toMutableList()))
            return toResponses(listOf(post), authorId).first()
        } catch (e: Exception) {
            stored.forEach(imageStorage::delete)
            throw e
        }
    }

    @Transactional
    fun update(postId: Long, userId: Long, content: String): PostResponse {
        val post = postRepository.findWithAuthor(postId) ?: throw NotFoundException("게시글을 찾을 수 없습니다.")
        if (post.author.id != userId) throw ForbiddenException()
        val text = content.trim()
        if (text.isEmpty() && post.imagePaths.isEmpty()) throw BadRequestException("내용을 입력해 주세요.")
        if (text.length > 2000) throw BadRequestException("내용은 2000자 이하로 입력해 주세요.")
        post.content = text
        return toResponses(listOf(post), userId).first()
    }

    @Transactional
    fun delete(postId: Long, userId: Long) {
        val post = postRepository.findWithAuthor(postId) ?: throw NotFoundException("게시글을 찾을 수 없습니다.")
        if (post.author.id != userId) throw ForbiddenException()
        val paths = post.imagePaths.toList()
        likeRepository.deleteAllByPostId(postId)
        commentRepository.deleteAllByPostId(postId)
        postRepository.delete(post)
        paths.forEach(imageStorage::delete)
    }

    @Transactional
    fun like(postId: Long, userId: Long): LikeResponse {
        val post = postRepository.findByIdOrNull(postId) ?: throw NotFoundException("게시글을 찾을 수 없습니다.")
        if (likeRepository.findByPostIdAndUserId(postId, userId) == null) {
            likeRepository.save(PostLike(post = post, user = userRepository.getReferenceById(userId)))
        }
        return LikeResponse(true, likeRepository.countByPostId(postId))
    }

    @Transactional
    fun unlike(postId: Long, userId: Long): LikeResponse {
        if (!postRepository.existsById(postId)) throw NotFoundException("게시글을 찾을 수 없습니다.")
        likeRepository.findByPostIdAndUserId(postId, userId)?.let(likeRepository::delete)
        return LikeResponse(false, likeRepository.countByPostId(postId))
    }

    @Transactional(readOnly = true)
    fun comments(postId: Long): List<CommentResponse> {
        if (!postRepository.existsById(postId)) throw NotFoundException("게시글을 찾을 수 없습니다.")
        return commentRepository.findByPostId(postId).map(CommentResponse::of)
    }

    @Transactional
    fun addComment(postId: Long, userId: Long, content: String): CommentResponse {
        val post = postRepository.findByIdOrNull(postId) ?: throw NotFoundException("게시글을 찾을 수 없습니다.")
        val text = content.trim()
        if (text.isEmpty()) throw BadRequestException("댓글 내용을 입력해 주세요.")
        if (text.length > 500) throw BadRequestException("댓글은 500자 이하로 입력해 주세요.")
        val author = userRepository.findByIdOrNull(userId) ?: throw NotFoundException("사용자를 찾을 수 없습니다.")
        return CommentResponse.of(commentRepository.save(Comment(post = post, author = author, content = text)))
    }

    @Transactional
    fun deleteComment(commentId: Long, userId: Long) {
        val comment = commentRepository.findByIdOrNull(commentId) ?: throw NotFoundException("댓글을 찾을 수 없습니다.")
        // 댓글 작성자 또는 게시글 작성자가 삭제할 수 있다.
        if (comment.author.id != userId && comment.post.author.id != userId) throw ForbiddenException()
        commentRepository.delete(comment)
    }

    private fun toPage(posts: List<Post>, limit: Int, viewerId: Long?): PostPage {
        val page = posts.take(limit)
        val nextCursor = if (posts.size > limit) page.last().id else null
        return PostPage(toResponses(page, viewerId), nextCursor)
    }

    private fun toResponses(posts: List<Post>, viewerId: Long?): List<PostResponse> {
        if (posts.isEmpty()) return emptyList()
        val ids = posts.map { it.id!! }
        val likeCounts = likeRepository.countByPostIds(ids).associate { (it[0] as Long) to (it[1] as Long) }
        val commentCounts = commentRepository.countByPostIds(ids).associate { (it[0] as Long) to (it[1] as Long) }
        val liked = viewerId?.let { likeRepository.findLikedPostIds(it, ids).toSet() } ?: emptySet()
        return posts.map { post ->
            PostResponse(
                id = post.id!!,
                author = UserSummary.of(post.author),
                content = post.content,
                imageUrls = post.imagePaths.toList(),
                likeCount = likeCounts[post.id] ?: 0,
                commentCount = commentCounts[post.id] ?: 0,
                likedByMe = post.id in liked,
                createdAt = post.createdAt,
            )
        }
    }

    companion object {
        const val MAX_IMAGES = 5
    }
}
