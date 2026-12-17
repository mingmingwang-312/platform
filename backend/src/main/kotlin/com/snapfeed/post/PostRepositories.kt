package com.snapfeed.post

import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface PostRepository : JpaRepository<Post, Long> {
    @Query("select p from Post p join fetch p.author where (:cursor is null or p.id < :cursor) order by p.id desc")
    fun findPage(cursor: Long?, pageable: Pageable): List<Post>

    @Query("select p from Post p join fetch p.author where p.author.id in :authorIds and (:cursor is null or p.id < :cursor) order by p.id desc")
    fun findPageByAuthors(authorIds: Collection<Long>, cursor: Long?, pageable: Pageable): List<Post>

    @Query("select p from Post p join fetch p.author where p.id = :id")
    fun findWithAuthor(id: Long): Post?

    fun countByAuthorId(authorId: Long): Long
}

interface PostLikeRepository : JpaRepository<PostLike, Long> {
    fun findByPostIdAndUserId(postId: Long, userId: Long): PostLike?
    fun countByPostId(postId: Long): Long

    @Query("select l.post.id, count(l) from PostLike l where l.post.id in :postIds group by l.post.id")
    fun countByPostIds(postIds: Collection<Long>): List<Array<Any>>

    @Query("select l.post.id from PostLike l where l.user.id = :userId and l.post.id in :postIds")
    fun findLikedPostIds(userId: Long, postIds: Collection<Long>): List<Long>

    @Modifying
    @Query("delete from PostLike l where l.post.id = :postId")
    fun deleteAllByPostId(postId: Long)
}

interface CommentRepository : JpaRepository<Comment, Long> {
    @Query("select c from Comment c join fetch c.author where c.post.id = :postId order by c.id asc")
    fun findByPostId(postId: Long): List<Comment>

    @Query("select c.post.id, count(c) from Comment c where c.post.id in :postIds group by c.post.id")
    fun countByPostIds(postIds: Collection<Long>): List<Array<Any>>

    @Modifying
    @Query("delete from Comment c where c.post.id = :postId")
    fun deleteAllByPostId(postId: Long)
}
