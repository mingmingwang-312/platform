package com.moim

import com.moim.push.PushSubscriptionRepository
import com.moim.push.WebPush
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import tools.jackson.databind.ObjectMapper
import java.security.interfaces.ECPublicKey
import kotlin.test.assertEquals

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PushApiTest {
    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper
    @Autowired lateinit var subscriptions: PushSubscriptionRepository

    private fun body(r: org.springframework.test.web.servlet.ResultActionsDsl) = objectMapper.readTree(r.andReturn().response.contentAsString)
    private fun guest(name: String) = body(mockMvc.post("/api/auth/guest") { contentType = MediaType.APPLICATION_JSON; content = """{"name":"$name"}""" })["token"].asString()
    private fun post(url: String, token: String, json: String = "{}") = mockMvc.post(url) { contentType = MediaType.APPLICATION_JSON; content = json; header("Authorization", "Bearer $token") }
    private fun notices(token: String) = body(mockMvc.get("/api/notifications") { header("Authorization", "Bearer $token") }).filter { it["type"].asString() == "NOTICE" }

    @Test
    fun subscribeAndNoticeUpdate() {
        // 공개키는 로그인 없이 받을 수 있고, 매번 같은 키
        val key = body(mockMvc.get("/api/push/key").andExpect { status { isOk() } })["publicKey"].asString()
        assertEquals(65, WebPush.unb64(key).size)
        assertEquals(key, body(mockMvc.get("/api/push/key"))["publicKey"].asString())

        val owner = guest("방장")
        val member = guest("멤버")
        val group = body(post("/api/groups", owner, """{"name":"푸시 모임"}"""))
        val gid = group["id"].asLong()
        post("/api/invites/${group["inviteCode"].asString()}/join", member)

        val p256dh = WebPush.b64(WebPush.rawPublic(WebPush.newKeyPair().public as ECPublicKey))
        val auth = WebPush.b64(ByteArray(16) { 1 })
        val sub = """{"endpoint":"https://push.invalid/sub/1","keys":{"p256dh":"$p256dh","auth":"$auth"}}"""
        mockMvc.post("/api/push/subscribe") { contentType = MediaType.APPLICATION_JSON; content = sub }.andExpect { status { isUnauthorized() } }
        post("/api/push/subscribe", member, sub).andExpect { status { isNoContent() } }
        post("/api/push/subscribe", member, sub).andExpect { status { isNoContent() } }
        assertEquals(1, subscriptions.findAll().count { it.endpoint == "https://push.invalid/sub/1" })
        post("/api/push/subscribe", member, """{"endpoint":"https://push.invalid/2","keys":{"p256dh":"bad","auth":"$auth"}}""").andExpect { status { isBadRequest() } }

        val nid = body(post("/api/groups/$gid/posts", owner, """{"type":"NOTICE","title":"토요일 모임","body":"7시","notifyAll":true}"""))["id"].asLong()
        assertEquals(1, notices(member).size)

        val patch = { json: String -> mockMvc.patch("/api/posts/$nid") { contentType = MediaType.APPLICATION_JSON; content = json; header("Authorization", "Bearer $owner") } }
        // 고정만 바꾸면 알림 없음
        patch("""{"pinned":true,"notifyAll":true}""").andExpect { status { isOk() } }
        assertEquals(1, notices(member).size)
        // 내용이 바뀌면 알림
        patch("""{"title":"토요일 모임 (8시로 변경)","notifyAll":true}""").andExpect { status { isOk() } }
        val list = notices(member)
        assertEquals(2, list.size)
        assertEquals("공지가 수정됐어요: 토요일 모임 (8시로 변경)", list[0]["text"].asString())
        // 알림 끄고 수정하면 조용히
        patch("""{"body":"8시 30분","notifyAll":false}""").andExpect { status { isOk() } }
        assertEquals(2, notices(member).size)

        post("/api/push/unsubscribe", member, """{"endpoint":"https://push.invalid/sub/1"}""").andExpect { status { isNoContent() } }
        assertEquals(0, subscriptions.findAll().count { it.endpoint == "https://push.invalid/sub/1" })
    }

    @Test
    fun handoffCarriesLogin() {
        val token = guest("이어받기")
        mockMvc.post("/api/auth/handoff").andExpect { status { isUnauthorized() } }
        val code = body(post("/api/auth/handoff", token).andExpect { status { isOk() } })["code"].asString()
        val res = body(mockMvc.post("/api/auth/handoff/$code").andExpect { status { isOk() } })
        assertEquals("이어받기", res["user"]["name"].asString())
        val me = body(mockMvc.get("/api/me") { header("Authorization", "Bearer ${res["token"].asString()}") })
        assertEquals("이어받기", me["name"].asString())
        mockMvc.post("/api/auth/handoff/nope").andExpect { status { isNotFound() } }
    }
}
