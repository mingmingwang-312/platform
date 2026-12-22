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
class GroupController(private val service: GroupService) {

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

    @GetMapping("/invites/{code}")
    fun invite(@LoginUser userId: Long?, @PathVariable code: String) = service.invite(code, userId)

    @PostMapping("/invites/{code}/join")
    fun join(@LoginUser userId: Long, @PathVariable code: String) = service.join(code, userId)

    @PutMapping("/groups/{groupId}/nickname")
    fun nickname(@LoginUser userId: Long, @PathVariable groupId: Long, @RequestBody req: NicknameRequest) =
        service.setNickname(groupId, userId, req.nickname)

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
