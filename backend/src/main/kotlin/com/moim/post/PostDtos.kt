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
)

data class UpdatePostRequest(
    val title: String? = null,
    val body: String? = null,
    val eventAt: LocalDateTime? = null,
    val clearEvent: Boolean = false,
    val places: List<PlaceDto>? = null,
    val attendanceEnabled: Boolean? = null,
    val pinned: Boolean? = null,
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
data class AttendeeDto(val user: UserDto, val role: Role?, val status: AttendanceStatus)
data class AttendanceListDto(val going: List<AttendeeDto>, val notGoing: List<AttendeeDto>, val capacity: Int?)
