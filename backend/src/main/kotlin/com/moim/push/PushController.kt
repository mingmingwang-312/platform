package com.moim.push

import com.moim.auth.LoginUser
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/push")
class PushController(private val service: PushService) {

    @GetMapping("/key")
    fun key() = service.publicKey()

    @PostMapping("/subscribe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun subscribe(@LoginUser userId: Long, @RequestBody req: SubscribeRequest) = service.subscribe(userId, req)

    @PostMapping("/unsubscribe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun unsubscribe(@LoginUser userId: Long, @RequestBody req: UnsubscribeRequest) = service.unsubscribe(userId, req.endpoint)
}
