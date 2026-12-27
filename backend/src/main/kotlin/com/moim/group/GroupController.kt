package com.moim.group

import com.moim.auth.LoginUser
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class GroupController(private val service: GroupService, private val meetups: MeetupService) {

    @GetMapping("/groups")
    fun mine(@LoginUser userId: Long) = service.myGroups(userId)

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@LoginUser userId: Long, @RequestBody req: GroupRequest) = service.create(userId, req)

    @GetMapping("/groups/{groupId}")
    fun get(@LoginUser userId: Long, @PathVariable groupId: Long) = service.get(groupId, userId)

    @PutMapping("/groups/{groupId}")
    fun update(@LoginUser userId: Long, @PathVariable groupId: Long, @RequestBody req: GroupRequest) =
        service.update(groupId, userId, req)

    @DeleteMapping("/groups/{groupId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@LoginUser userId: Long, @PathVariable groupId: Long) = service.delete(groupId, userId)

    @PostMapping("/groups/{groupId}/end")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun end(@LoginUser userId: Long, @PathVariable groupId: Long) = service.end(groupId, userId)

    @PostMapping("/groups/{groupId}/reopen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun reopen(@LoginUser userId: Long, @PathVariable groupId: Long) = service.reopen(groupId, userId)

    @PostMapping("/groups/{groupId}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun leave(@LoginUser userId: Long, @PathVariable groupId: Long) = service.leave(groupId, userId)

    @PostMapping("/groups/{groupId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun read(@LoginUser userId: Long, @PathVariable groupId: Long) = service.markRead(groupId, userId)

    @PostMapping("/groups/{groupId}/invite/rotate")
    fun rotate(@LoginUser userId: Long, @PathVariable groupId: Long) = service.rotateInvite(groupId, userId)

    // ---------- 게시판 방의 소모임 ----------

    @GetMapping("/groups/{groupId}/meetups")
    fun meetups(@LoginUser userId: Long, @PathVariable groupId: Long) = meetups.list(groupId, userId)

    @PostMapping("/groups/{groupId}/meetups")
    @ResponseStatus(HttpStatus.CREATED)
    fun openMeetup(@LoginUser userId: Long, @PathVariable groupId: Long, @RequestBody req: MeetupRequest) =
        service.openMeetup(groupId, userId, req)

    /** 참여 전에 보는 소모임 정보. 글·명단·계좌는 들어 있지 않다. */
    @GetMapping("/meetups/{meetupId}")
    fun meetup(@LoginUser userId: Long, @PathVariable meetupId: Long) = meetups.get(meetupId, userId)

    @PostMapping("/meetups/{meetupId}/join")
    fun joinMeetup(@LoginUser userId: Long, @PathVariable meetupId: Long) = service.joinMeetup(meetupId, userId)

    // ---------- 내 방 연결 ----------

    @GetMapping("/links")
    fun links(@LoginUser userId: Long) = meetups.myBoards(userId)

    @PostMapping("/links")
    fun createLink(@LoginUser userId: Long, @RequestBody req: LinkRequest) = meetups.link(userId, null, req.groupIds)

    @PutMapping("/links/{linkId}")
    fun updateLink(@LoginUser userId: Long, @PathVariable linkId: String, @RequestBody req: LinkRequest) =
        meetups.link(userId, linkId, req.groupIds)

    @DeleteMapping("/links/{linkId}")
    fun deleteLink(@LoginUser userId: Long, @PathVariable linkId: String) = meetups.deleteLink(userId, linkId)

    @GetMapping("/invites/{code}")
    fun invite(@LoginUser userId: Long?, @PathVariable code: String) = service.invite(code, userId)

    @PostMapping("/invites/{code}/join")
    fun join(@LoginUser userId: Long, @PathVariable code: String) = service.join(code, userId)

    @PutMapping("/groups/{groupId}/profile")
    fun profile(@LoginUser userId: Long, @PathVariable groupId: Long, @RequestBody req: GroupProfileRequest) =
        service.setProfile(groupId, userId, req)

    @GetMapping("/groups/{groupId}/members")
    fun members(@LoginUser userId: Long, @PathVariable groupId: Long) = service.members(groupId, userId)

    @PostMapping("/groups/{groupId}/members/{memberId}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun approve(@LoginUser userId: Long, @PathVariable groupId: Long, @PathVariable memberId: Long) =
        service.approve(groupId, userId, memberId, true)

    @PostMapping("/groups/{groupId}/members/{memberId}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun reject(@LoginUser userId: Long, @PathVariable groupId: Long, @PathVariable memberId: Long) =
        service.approve(groupId, userId, memberId, false)

    @PutMapping("/groups/{groupId}/members/{memberId}/role")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun role(@LoginUser userId: Long, @PathVariable groupId: Long, @PathVariable memberId: Long, @RequestBody req: RoleRequest) =
        service.setRole(groupId, userId, memberId, req.role)

    @DeleteMapping("/groups/{groupId}/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun kick(@LoginUser userId: Long, @PathVariable groupId: Long, @PathVariable memberId: Long) =
        service.kick(groupId, userId, memberId)
}
