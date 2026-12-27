package com.moim.post

import com.moim.group.Role
import com.moim.user.UserDto
import java.time.Instant
import java.time.LocalDateTime

data class PlaceDto(
    val label: String? = null,
    val name: String = "",
    val address: String? = null,
    val time: String? = null,
    val memo: String? = null,
)

data class PollOptionDto(val id: Long, val text: String, val votes: Int)

data class PollDto(
    val options: List<PollOptionDto>,
    val voters: Int,
    val myOptionId: Long?,
    val deadline: LocalDateTime?,
    val closed: Boolean,
)

data class AttendanceSummaryDto(
    val going: Long,
    val notGoing: Long,
    val capacity: Int?,
    val myStatus: AttendanceStatus?,
    val open: Boolean,
    val companionsAllowed: Boolean,
    val myCompanions: List<String>,
    /** 동반인 이름을 모두 보고 입금을 확인할 수 있는지. 방장·부방장, 게시글이면 글쓴이도. */
    val canManage: Boolean,
)

/** WAITING: 아직 송금 전, SENT: 본인이 송금 완료를 누름, CONFIRMED: 운영진이 입금 확인. */
enum class FeeStatus { WAITING, SENT, CONFIRMED }

/** 한 사람(동반인 포함)의 회비. amount는 확인됐으면 낸 금액, 아니면 앞으로 낼 금액. */
data class MemberFeeDto(val people: Int, val amount: Long, val status: FeeStatus)

data class FeeDto(
    val amount: Int,
    val bank: String?,
    val account: String?,
    val holder: String?,
    val payLink: String?,
    /** 참석하지 않으면 null. */
    val mine: MemberFeeDto?,
)

data class FeeRequest(
    val amount: Int = 0,
    val bank: String? = null,
    val account: String? = null,
    val holder: String? = null,
    val payLink: String? = null,
)

data class AuthorDto(val user: UserDto, val role: Role?)

data class PostDto(
    val id: Long,
    val groupId: Long,
    val type: PostType,
    val author: AuthorDto,
    val title: String?,
    val body: String,
    val images: List<String>,
    val places: List<PlaceDto>,
    val poll: PollDto?,
    val eventAt: LocalDateTime?,
    val attendance: AttendanceSummaryDto?,
    val fee: FeeDto?,
    val pinned: Boolean,
    val archived: Boolean,
    val likeCount: Long,
    val liked: Boolean,
    val commentCount: Long,
    val mentionsMe: Boolean,
    val canEdit: Boolean,
    val createdAt: Instant,
)

data class CreatePostRequest(
    val type: PostType = PostType.POST,
    val title: String? = null,
    val body: String = "",
    val imageUrls: List<String> = emptyList(),
    val eventAt: LocalDateTime? = null,
    val places: List<PlaceDto> = emptyList(),
    val attendanceEnabled: Boolean = false,
    val archivePrevious: Boolean = true,
    val pinned: Boolean = true,
    val notifyAll: Boolean = true,
    val pollOptions: List<String> = emptyList(),
    val pollDeadline: LocalDateTime? = null,
    val companionsAllowed: Boolean = false,
    val fee: FeeRequest? = null,
)

data class UpdatePostRequest(
    val title: String? = null,
    val body: String? = null,
    val eventAt: LocalDateTime? = null,
    val clearEvent: Boolean = false,
    val places: List<PlaceDto>? = null,
    val attendanceEnabled: Boolean? = null,
    val pinned: Boolean? = null,
    val companionsAllowed: Boolean? = null,
    val fee: FeeRequest? = null,
    val clearFee: Boolean = false,
    /** 공지 내용이 바뀌면 멤버 모두에게 알림(앱 안 + 휴대폰). */
    val notifyAll: Boolean = false,
)

data class CommentDto(
    val id: Long,
    val author: AuthorDto,
    val body: String,
    val createdAt: Instant,
    val canDelete: Boolean,
    val parentId: Long?,
    val replies: List<CommentDto> = emptyList(),
)
data class CommentRequest(val body: String, val parentId: Long? = null)
data class VoteRequest(val optionId: Long)
data class AttendanceRequest(val status: AttendanceStatus?)
data class CompanionsRequest(val names: List<String> = emptyList())
data class FeeSentRequest(val sent: Boolean)
data class FeeConfirmRequest(val confirmed: Boolean)

/** companions(이름)는 관리하는 사람(방장·부방장, 게시글이면 글쓴이도)과 데려오는 본인에게만 주고, 다른 멤버는 companionCount(인원)만 본다. fee는 관리하는 사람에게만 준다. */
data class AttendeeDto(
    val user: UserDto,
    val role: Role?,
    val status: AttendanceStatus,
    val companionCount: Int,
    val companions: List<String>,
    val fee: MemberFeeDto?,
    /** 연결된 다른 방에서 온 사람이면 그 방 이름. */
    val room: String?,
)
data class FeeTotalDto(val amount: Int, val collected: Long, val expected: Long)
data class AttendanceListDto(
    val going: List<AttendeeDto>,
    val notGoing: List<AttendeeDto>,
    val goingCount: Long,
    val capacity: Int?,
    /** 관리하는 사람에게만 준다. */
    val feeTotal: FeeTotalDto?,
)

data class CalendarEventDto(
    val postId: Long,
    val type: PostType,
    val groupId: Long,
    val groupName: String,
    val title: String?,
    val eventAt: LocalDateTime,
    val placeName: String?,
    val attendanceEnabled: Boolean,
    val going: Long,
    val myStatus: AttendanceStatus?,
)
