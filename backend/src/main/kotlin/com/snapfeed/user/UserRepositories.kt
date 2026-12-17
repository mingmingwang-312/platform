package com.snapfeed.user

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface UserRepository : JpaRepository<User, Long> {
    fun findByUsername(username: String): User?
    fun existsByUsername(username: String): Boolean

    @Query("select u from User u where lower(u.username) like lower(concat('%', :q, '%')) or lower(u.displayName) like lower(concat('%', :q, '%')) order by u.username")
    fun search(q: String): List<User>
}

interface FollowRepository : JpaRepository<Follow, Long> {
    fun findByFollowerIdAndFolloweeId(followerId: Long, followeeId: Long): Follow?
    fun existsByFollowerIdAndFolloweeId(followerId: Long, followeeId: Long): Boolean
    fun countByFolloweeId(followeeId: Long): Long
    fun countByFollowerId(followerId: Long): Long

    @Query("select f.followee.id from Follow f where f.follower.id = :followerId")
    fun findFolloweeIds(followerId: Long): List<Long>
}
