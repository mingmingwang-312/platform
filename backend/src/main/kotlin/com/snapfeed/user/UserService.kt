package com.snapfeed.user

import com.snapfeed.common.BadRequestException
import com.snapfeed.common.NotFoundException
import com.snapfeed.common.UserSummary
import com.snapfeed.post.ImageStorage
import com.snapfeed.post.PostRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile

data class ProfileResponse(
    val id: Long,
    val username: String,
    val displayName: String,
    val bio: String,
    val avatarUrl: String?,
    val postCount: Long,
    val followerCount: Long,
    val followingCount: Long,
    val followedByMe: Boolean,
    val isMe: Boolean,
)

data class FollowResponse(val following: Boolean, val followerCount: Long)

@Service
class UserService(
    private val userRepository: UserRepository,
    private val followRepository: FollowRepository,
    private val postRepository: PostRepository,
    private val imageStorage: ImageStorage,
) {

    @Transactional(readOnly = true)
    fun summary(userId: Long): UserSummary = UserSummary.of(find(userId))

    @Transactional(readOnly = true)
    fun profile(username: String, viewerId: Long?): ProfileResponse = toProfile(findByUsername(username), viewerId)

    @Transactional(readOnly = true)
    fun search(query: String): List<UserSummary> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return userRepository.search(q).take(20).map(UserSummary::of)
    }

    @Transactional
    fun updateProfile(userId: Long, displayName: String?, bio: String?, avatar: MultipartFile?): ProfileResponse {
        val user = find(userId)
        displayName?.trim()?.let {
            if (it.isEmpty() || it.length > 50) throw BadRequestException("이름은 1~50자로 입력해 주세요.")
            user.displayName = it
        }
        bio?.trim()?.let {
            if (it.length > 300) throw BadRequestException("소개는 300자 이하로 입력해 주세요.")
            user.bio = it
        }
        if (avatar != null && !avatar.isEmpty) {
            val old = user.avatarPath
            user.avatarPath = imageStorage.store(avatar)
            old?.let(imageStorage::delete)
        }
        return toProfile(user, userId)
    }

    @Transactional
    fun follow(username: String, viewerId: Long): FollowResponse {
        val target = findByUsername(username)
        if (target.id == viewerId) throw BadRequestException("자기 자신은 팔로우할 수 없습니다.")
        if (!followRepository.existsByFollowerIdAndFolloweeId(viewerId, target.id!!)) {
            followRepository.save(Follow(follower = find(viewerId), followee = target))
        }
        return FollowResponse(true, followRepository.countByFolloweeId(target.id!!))
    }

    @Transactional
    fun unfollow(username: String, viewerId: Long): FollowResponse {
        val target = findByUsername(username)
        followRepository.findByFollowerIdAndFolloweeId(viewerId, target.id!!)?.let(followRepository::delete)
        return FollowResponse(false, followRepository.countByFolloweeId(target.id!!))
    }

    private fun toProfile(user: User, viewerId: Long?): ProfileResponse {
        val id = user.id!!
        return ProfileResponse(
            id = id,
            username = user.username,
            displayName = user.displayName,
            bio = user.bio,
            avatarUrl = user.avatarPath,
            postCount = postRepository.countByAuthorId(id),
            followerCount = followRepository.countByFolloweeId(id),
            followingCount = followRepository.countByFollowerId(id),
            followedByMe = viewerId != null && viewerId != id && followRepository.existsByFollowerIdAndFolloweeId(viewerId, id),
            isMe = viewerId == id,
        )
    }

    private fun find(userId: Long): User =
        userRepository.findByIdOrNull(userId) ?: throw NotFoundException("사용자를 찾을 수 없습니다.")

    private fun findByUsername(username: String): User =
        userRepository.findByUsername(username.lowercase()) ?: throw NotFoundException("사용자를 찾을 수 없습니다.")
}
