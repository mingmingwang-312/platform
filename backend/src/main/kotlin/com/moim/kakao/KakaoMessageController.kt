package com.moim.kakao

import com.moim.auth.LoginUser
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

data class KakaoMessageOnRequest(val code: String, val redirectUri: String)

data class KakaoMessageTestRequest(val userId: Long)

/** 공지·태그를 카카오톡 메시지로 주고받는 설정. */
@RestController
@RequestMapping("/api/kakao-message")
class KakaoMessageController(private val service: KakaoMessageService) {

    @GetMapping
    fun status(@LoginUser userId: Long) = service.status(userId)

    /** 친구 목록·메시지 전송 동의를 받는 카카오 화면 주소. */
    @GetMapping("/url")
    fun url(@LoginUser userId: Long, @RequestParam redirectUri: String) = mapOf("url" to service.consentUrl(redirectUri))

    @PostMapping
    fun turnOn(@LoginUser userId: Long, @RequestBody req: KakaoMessageOnRequest) = service.turnOn(userId, req.code, req.redirectUri)

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun turnOff(@LoginUser userId: Long) = service.turnOff(userId)

    @GetMapping("/friends")
    fun friends(@LoginUser userId: Long) = service.reachableFriends(userId)

    /** 친구 한 명에게 시험 카톡을 바로 보내고 결과를 알려 준다. */
    @PostMapping("/test")
    fun test(@LoginUser userId: Long, @RequestBody req: KakaoMessageTestRequest) = service.sendTest(userId, req.userId)
}
