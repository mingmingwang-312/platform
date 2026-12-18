package com.moim.notify

import com.moim.auth.LoginUser
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

data class SendMessageRequest(val body: String, val askProfile: Boolean = false)

@RestController
@RequestMapping("/api")
class NotifyController(private val service: NotifyService) {

    @GetMapping("/notifications")
    fun notifications(@LoginUser userId: Long) = service.listNotifications(userId)

    @PostMapping("/notifications/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun readNotifications(@LoginUser userId: Long) = service.readAllNotifications(userId)

    @GetMapping("/messages")
    fun messages(@LoginUser userId: Long) = service.listMessages(userId)

    @PostMapping("/messages/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun readMessages(@LoginUser userId: Long) = service.readAllMessages(userId)

    @GetMapping("/me/unread")
    fun unread(@LoginUser userId: Long) = service.unread(userId)

    @PostMapping("/groups/{groupId}/members/{memberId}/message")
    @ResponseStatus(HttpStatus.CREATED)
    fun send(
        @LoginUser userId: Long,
        @PathVariable groupId: Long,
        @PathVariable memberId: Long,
        @RequestBody req: SendMessageRequest,
    ) = service.sendMessage(groupId, userId, memberId, req.body, req.askProfile)
}
