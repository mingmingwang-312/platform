package com.moim.post

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

enum class PostType { POST, NOTICE, POLL }
enum class AttendanceStatus { GOING, NOT_GOING }

/**
 * 모임 안의 글. 게시글·공지·투표가 모두 이 테이블에 들어간다.
 * 공지에 일정(eventAt)을 붙이면 '일정 공지'가 되어 참석 체크를 받을 수 있다.
 * 멤버가 쓰는 게시글에도 일정을 붙일 수 있지만, 모임의 '다음 일정'이 되는 것은 일정 공지뿐이다.
 * 다음 일정 공지를 올리면 이전 일정 공지는 archived(지난 일정)로 내려간다.
 */
@Entity
@Table(name = "posts")
class Post(
    @Column(nullable = false) val groupId: Long,
    @Column(nullable = false) val authorId: Long,
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) val type: PostType,
    @Column(length = 100) var title: String?,
    @Column(length = 4000) var body: String,
    var eventAt: LocalDateTime? = null,
    @Column(nullable = false) var attendanceEnabled: Boolean = false,
    @Column(nullable = false) var pinned: Boolean = false,
    @Column(nullable = false) var archived: Boolean = false,
    var pollDeadline: LocalDateTime? = null,
    /** 멤버가 동반인을 적을 수 있는지. 이미 있던 공지는 null(받지 않음). */
    var companionsAllowed: Boolean? = null,
    /** 1인 회비(원). null이면 회비를 받지 않는다. */
    var feeAmount: Int? = null,
    @Column(length = 20) var feeBank: String? = null,
    @Column(length = 40) var feeAccount: String? = null,
    @Column(length = 20) var feeHolder: String? = null,
    /** 카카오페이 송금 링크(QR에 들어 있는 주소). 없으면 화면에서 보내기 버튼을 숨긴다. */
    @Column(length = 300) var feePayLink: String? = null,
    @Column(nullable = false) val createdAt: Instant = Instant.now(),
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
) {
    val isSchedule: Boolean get() = type == PostType.NOTICE && eventAt != null

    /** 참석을 바꿀 수 있는지. 공지는 지난 일정으로 내릴 때, 게시글은 일정 날짜가 지나면 닫힌다. */
    fun takesAttendance(today: LocalDate): Boolean = attendanceEnabled && !archived && (type == PostType.NOTICE || !isPast(today))

    /** 기간(일정 날짜, 일정이 없으면 투표 마감일)이 [today]보다 앞이면 지난 공지다. 당일에는 아직 보여 준다. */
    fun isPast(today: LocalDate): Boolean = (eventAt ?: pollDeadline)?.toLocalDate()?.isBefore(today) == true
}

@Entity
@Table(name = "post_images")
class PostImage(
    @Column(nullable = false) val postId: Long,
    @Column(nullable = false) val url: String,
    @Column(nullable = false) val ord: Int,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)

/** 일정 공지의 장소(1차, 2차 …) 또는 게시글에 붙인 위치. */
@Entity
@Table(name = "post_places")
class PostPlace(
    @Column(nullable = false) val postId: Long,
    @Column(nullable = false) val ord: Int,
    @Column(length = 20) val label: String?,
    @Column(nullable = false, length = 100) val name: String,
    @Column(length = 200) val address: String?,
    @Column(length = 50) val time: String?,
    @Column(length = 200) val memo: String?,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)

@Entity
@Table(name = "poll_options")
class PollOption(
    @Column(nullable = false) val postId: Long,
    @Column(nullable = false) val ord: Int,
    @Column(nullable = false, length = 100) val text: String,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)

@Entity
@Table(name = "poll_votes", uniqueConstraints = [UniqueConstraint(columnNames = ["postId", "userId"])])
class PollVote(
    @Column(nullable = false) val postId: Long,
    @Column(nullable = false) var optionId: Long,
    @Column(nullable = false) val userId: Long,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)

@Entity
@Table(name = "attendances", uniqueConstraints = [UniqueConstraint(columnNames = ["postId", "userId"])])
class Attendance(
    @Column(nullable = false) val postId: Long,
    @Column(nullable = false) val userId: Long,
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) var status: AttendanceStatus,
    @Column(nullable = false) var updatedAt: Instant = Instant.now(),
    /** 본인이 송금했다고 한 인원 수(본인+동반인). 나중에 동반인이 늘면 늘어난 만큼만 더 내면 된다. */
    var feeSentCount: Int? = null,
    /** 운영진이 입금을 확인한 인원 수. */
    var feeConfirmedCount: Int? = null,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)

/** 참석하는 멤버가 데려오는, 가입하지 않은 사람. 참석 인원과 정원에 같이 센다. */
@Entity
@Table(name = "attendance_companions")
class Companion(
    @Column(nullable = false) val postId: Long,
    @Column(nullable = false) val userId: Long,
    @Column(nullable = false) val ord: Int,
    @Column(nullable = false, length = 20) val name: String,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)

@Entity
@Table(name = "comments")
class Comment(
    @Column(nullable = false) val postId: Long,
    @Column(nullable = false) val authorId: Long,
    @Column(nullable = false, length = 1000) val body: String,
    @Column(nullable = false) val createdAt: Instant = Instant.now(),
    /** 대댓글이면 원 댓글 id. 대댓글의 대댓글은 같은 원 댓글 아래에 붙인다(한 단계만). */
    val parentId: Long? = null,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)

@Entity
@Table(name = "post_likes", uniqueConstraints = [UniqueConstraint(columnNames = ["postId", "userId"])])
class PostLike(
    @Column(nullable = false) val postId: Long,
    @Column(nullable = false) val userId: Long,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)

/** 글에서 @로 태그된 멤버. '나를 태그' 모아보기에 쓴다. */
@Entity
@Table(name = "post_mentions", uniqueConstraints = [UniqueConstraint(columnNames = ["postId", "userId"])])
class PostMention(
    @Column(nullable = false) val postId: Long,
    @Column(nullable = false) val userId: Long,
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) val id: Long = 0,
)
