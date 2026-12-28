package com.moim.post

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.time.Instant
import java.time.LocalDateTime

interface PostRepository : JpaRepository<Post, Long> {
    fun findAllByGroupIdAndTypeInOrderByIdDesc(groupId: Long, types: Collection<PostType>): List<Post>
    fun findAllByGroupIdAndTypeAndArchivedOrderByIdDesc(groupId: Long, type: PostType, archived: Boolean): List<Post>
    fun findAllByGroupId(groupId: Long): List<Post>
    fun findAllByAuthorId(authorId: Long): List<Post>
    fun findAllByGroupIdInAndEventAtGreaterThanEqualAndEventAtLessThanOrderByEventAt(
        groupIds: Collection<Long>, from: LocalDateTime, to: LocalDateTime,
    ): List<Post>
    fun findAllByGroupIdAndTypeAndEventAtGreaterThanEqual(groupId: Long, type: PostType, from: LocalDateTime): List<Post>
    fun countByGroupIdAndCreatedAtAfterAndAuthorIdNot(groupId: Long, after: Instant, authorId: Long): Long

    @Query("select p.groupId as groupId, count(p) as total from Post p group by p.groupId")
    fun countByGroup(): List<GroupPostCount>
}

interface GroupPostCount {
    val groupId: Long
    val total: Long
}

interface PostImageRepository : JpaRepository<PostImage, Long> {
    fun findAllByPostIdOrderByOrd(postId: Long): List<PostImage>
    fun findAllByPostIdIn(postIds: Collection<Long>): List<PostImage>
    fun existsByUrl(url: String): Boolean
    fun deleteAllByPostId(postId: Long)
}

interface PostPlaceRepository : JpaRepository<PostPlace, Long> {
    fun findAllByPostIdOrderByOrd(postId: Long): List<PostPlace>
    fun deleteAllByPostId(postId: Long)
}

interface PollOptionRepository : JpaRepository<PollOption, Long> {
    fun findAllByPostIdOrderByOrd(postId: Long): List<PollOption>
    fun deleteAllByPostId(postId: Long)
}

interface PollVoteRepository : JpaRepository<PollVote, Long> {
    fun findAllByPostId(postId: Long): List<PollVote>
    fun findByPostIdAndUserId(postId: Long, userId: Long): PollVote?
    fun deleteAllByPostId(postId: Long)
    fun deleteAllByUserId(userId: Long)
}

interface AttendanceRepository : JpaRepository<Attendance, Long> {
    fun findAllByPostId(postId: Long): List<Attendance>
    fun findByPostIdAndUserId(postId: Long, userId: Long): Attendance?
    fun countByPostIdAndStatus(postId: Long, status: AttendanceStatus): Long
    fun deleteAllByPostId(postId: Long)
    fun deleteAllByUserId(userId: Long)
}

interface CompanionRepository : JpaRepository<Companion, Long> {
    fun findAllByPostIdOrderByOrd(postId: Long): List<Companion>
    fun findAllByPostIdAndUserIdOrderByOrd(postId: Long, userId: Long): List<Companion>
    fun countByPostId(postId: Long): Long
    fun deleteAllByPostId(postId: Long)
    fun deleteAllByPostIdAndUserId(postId: Long, userId: Long)
    fun deleteAllByUserId(userId: Long)
}

interface CommentRepository : JpaRepository<Comment, Long> {
    fun findAllByPostIdOrderById(postId: Long): List<Comment>
    fun countByPostId(postId: Long): Long
    fun deleteAllByPostId(postId: Long)
    fun deleteAllByParentId(parentId: Long)
    fun findAllByAuthorId(authorId: Long): List<Comment>
}

interface PostLikeRepository : JpaRepository<PostLike, Long> {
    fun countByPostId(postId: Long): Long
    fun existsByPostIdAndUserId(postId: Long, userId: Long): Boolean
    fun deleteByPostIdAndUserId(postId: Long, userId: Long)
    fun deleteAllByPostId(postId: Long)
    fun deleteAllByUserId(userId: Long)
}

interface PostMentionRepository : JpaRepository<PostMention, Long> {
    fun findAllByUserId(userId: Long): List<PostMention>
    fun existsByPostIdAndUserId(postId: Long, userId: Long): Boolean
    fun deleteAllByPostId(postId: Long)
    fun deleteAllByUserId(userId: Long)
}
