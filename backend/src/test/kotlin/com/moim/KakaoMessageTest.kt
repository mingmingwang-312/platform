package com.moim

import com.moim.kakao.KakaoMessageLinkRepository
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 글을 카톡 친구에게 골라 보내기. 카카오 서버 대신 가짜 서버를 띄워 실제 HTTP 요청까지 확인한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class KakaoMessageTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper
    @Autowired lateinit var links: KakaoMessageLinkRepository

    /** 인가 코드 "7"이면 회원번호 7의 토큰 "at-7"을 준다. "7-noscope"는 추가 동의를 안 한 경우. */
    companion object {
        data class Sent(val from: String, val uuids: String, val template: String)

        val sent = CopyOnWriteArrayList<Sent>()
        val friends = mutableMapOf<Long, List<Long>>()
        val expiredTokens = CopyOnWriteArrayList<String>()
        @Volatile var refreshStatus = 200
        @Volatile var sendError: Int? = null

        private fun HttpExchange.reply(status: Int, json: String) {
            val bytes = json.toByteArray()
            responseHeaders.add("Content-Type", "application/json")
            sendResponseHeaders(status, bytes.size.toLong())
            responseBody.use { it.write(bytes) }
        }

        private fun HttpExchange.form() = requestBody.readBytes().decodeToString().split("&").associate {
            val (k, v) = it.split("=", limit = 2)
            URLDecoder.decode(k, Charsets.UTF_8) to URLDecoder.decode(v, Charsets.UTF_8)
        }

        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/oauth/token") { ex ->
                val f = ex.form()
                if (f["grant_type"] == "refresh_token") {
                    val id = f.getValue("refresh_token").removePrefix("rt-")
                    if (refreshStatus == 200) ex.reply(200, """{"access_token":"new-$id","expires_in":21599}""")
                    else ex.reply(refreshStatus, """{"error":"invalid_grant"}""")
                } else {
                    val code = f.getValue("code")
                    val id = code.substringBefore("-")
                    val scope = if (code.endsWith("-noscope")) "profile_nickname" else "profile_nickname friends talk_message"
                    ex.reply(200, """{"access_token":"at-$id","refresh_token":"rt-$id","expires_in":21599,"scope":"$scope"}""")
                }
            }
            createContext("/") { ex ->
                val token = ex.requestHeaders.getFirst("Authorization").removePrefix("Bearer ")
                val id = token.substringAfter("-").toLong()
                when {
                    token in expiredTokens -> ex.reply(401, """{"code":-401,"msg":"expired"}""")
                    ex.requestURI.path == "/v2/user/me" -> ex.reply(200, """{"id":$id,"kakao_account":{"profile":{"nickname":"카카오$id"}}}""")
                    ex.requestURI.path == "/v1/api/talk/friends" -> {
                        val list = friends[id].orEmpty().joinToString(",") { """{"id":$it,"uuid":"u$it"}""" }
                        ex.reply(200, """{"elements":[$list],"total_count":${friends[id].orEmpty().size}}""")
                    }
                    ex.requestURI.path == "/v1/api/talk/friends/message/default/send" -> {
                        val f = ex.form()
                        val err = sendError
                        if (err != null) ex.reply(400, """{"code":$err,"msg":"no"}""")
                        else {
                            sent += Sent(token, f.getValue("receiver_uuids"), f.getValue("template_object"))
                            ex.reply(200, """{"successful_receiver_uuids":${f["receiver_uuids"]}}""")
                        }
                    }
                    else -> ex.reply(404, "{}")
                }
            }
            start()
        }

        @JvmStatic
        @DynamicPropertySource
        fun props(registry: DynamicPropertyRegistry) {
            val url = "http://127.0.0.1:${server.address.port}"
            registry.add("moim.kakao.rest-api-key") { "test-key" }
            registry.add("moim.kakao.message-enabled") { true }
            registry.add("moim.kakao.auth-url") { url }
            registry.add("moim.kakao.api-url") { url }
            registry.add("moim.site-url") { "https://site.test" }
        }
    }

    @BeforeEach
    fun reset() {
        links.deleteAll()
        sent.clear(); friends.clear(); expiredTokens.clear()
        refreshStatus = 200
        sendError = null
    }

    private fun call(method: HttpMethod, url: String, token: String? = null, body: String? = null, expect: Int = 200): JsonNode {
        val res = mockMvc.request(method, url) {
            if (body != null) { contentType = MediaType.APPLICATION_JSON; content = body }
            if (token != null) header("Authorization", "Bearer $token")
        }.andExpect { status { isEqualTo(expect) } }.andReturn().response
        return objectMapper.readTree(res.getContentAsString(Charsets.UTF_8).ifEmpty { "null" })
    }

    private fun login(kakaoId: Long) =
        call(HttpMethod.POST, "/api/auth/kakao", body = """{"code":"$kakaoId","redirectUri":"x"}""")["token"].asString()

    private fun turnOn(token: String, code: String, expect: Int = 200) =
        call(HttpMethod.POST, "/api/kakao-message", token, """{"code":"$code","redirectUri":"x"}""", expect)

    private fun status(token: String) = call(HttpMethod.GET, "/api/kakao-message", token)

    private fun group(owner: String, vararg members: String): Long {
        val g = call(HttpMethod.POST, "/api/groups", owner, """{"name":"볼링 모임"}""", 201)
        members.forEach { call(HttpMethod.POST, "/api/invites/${g["inviteCode"].asString()}/join", it) }
        return g["id"].asLong()
    }

    private fun notice(gid: Long, token: String, title: String = "토요일 7시") =
        call(HttpMethod.POST, "/api/groups/$gid/posts", token, """{"type":"NOTICE","title":"$title","body":"","notifyAll":true}""", 201)["id"].asLong()

    private fun userId(token: String) = call(HttpMethod.GET, "/api/me", token)["id"].asLong()

    private fun sendPost(token: String, postId: Long, vararg to: Long, expect: Int = 200) =
        call(HttpMethod.POST, "/api/posts/$postId/kakao", token, """{"userIds":[${to.joinToString(",")}]}""", expect)

    @Test
    fun authorPicksFriendsToSend() {
        val owner = login(1)
        val friend = login(2)      // 카톡 친구, 켬
        val off = login(3)         // 카톡 친구, 안 켬
        val stranger = login(4)    // 카톡 친구 아님, 켬
        val outsider = login(5)    // 카톡 친구, 켬, 모임 밖
        val gid = group(owner, friend, off, stranger)
        friends[1] = listOf(2, 3, 5)
        listOf(owner to "1", friend to "2", stranger to "4", outsider to "5").forEach { (t, c) -> turnOn(t, c) }

        val nid = call(HttpMethod.POST, "/api/groups/$gid/posts", owner,
            """{"type":"NOTICE","title":"토요일 7시","body":"","eventAt":"2099-12-26T19:00","notifyAll":true}""", 201)["id"].asLong()
        // 자동으로는 가지 않는다
        Thread.sleep(200)
        assertEquals(0, sent.size)

        val list = call(HttpMethod.GET, "/api/posts/$nid/kakao", owner).toList()
        assertEquals(listOf(userId(friend)), list.map { it["user"]["id"].asLong() })
        sendPost(owner, nid, expect = 400)
        sendPost(owner, nid, userId(outsider), expect = 400)
        sendPost(owner, nid, userId(stranger), userId(off), expect = 400)
        sendPost(friend, nid, userId(owner), expect = 403) // 남이 쓴 공지
        assertEquals(0, sent.size)

        val result = sendPost(owner, nid, userId(friend), userId(stranger))
        assertEquals(1, result["sent"].asInt())
        assertEquals("at-1", sent[0].from)
        assertEquals("""["u2"]""", sent[0].uuids)
        val template = objectMapper.readTree(sent[0].template)
        assertEquals("[볼링 모임]\n공지: 토요일 7시\n일정: 12월 26일(토) 오후 7:00", template["text"].asString())
        assertEquals("https://site.test/g/$gid/notice/$nid", template["link"]["mobile_web_url"].asString())
    }

    @Test
    fun mentionedFriendsComeFirst() {
        val owner = login(61)
        val a = login(62)
        val b = login(63)
        val gid = group(owner, a, b)
        friends[61] = listOf(62, 63)
        turnOn(owner, "61"); turnOn(a, "62"); turnOn(b, "63")
        val pid = call(HttpMethod.POST, "/api/groups/$gid/posts", owner, """{"body":"@카카오63 올 거지?"}""", 201)["id"].asLong()
        val list = call(HttpMethod.GET, "/api/posts/$pid/kakao", owner).toList()
        assertEquals(listOf("카카오63" to true, "카카오62" to false), list.map { it["user"]["name"].asString() to it["mentioned"].asBoolean() })
        assertEquals(2, sendPost(owner, pid, userId(a), userId(b))["sent"].asInt())
        assertTrue("태그했어요: @카카오63" in sent.first { "u63" in it.uuids }.template)
        assertTrue("새 글: " in sent.first { "u62" in it.uuids }.template)
    }

    @Test
    fun consentChecks() {
        val url = call(HttpMethod.GET, "/api/kakao-message/url?redirectUri=https://site.test/auth/kakao", login(11))["url"].asString()
        assertTrue("scope=friends%2Ctalk_message" in url)
        turnOn(login(11), "11-noscope", expect = 400)
        turnOn(login(11), "12", expect = 409) // 다른 카카오 계정
        val guest = call(HttpMethod.POST, "/api/auth/guest", body = """{"name":"게스트"}""", expect = 201)["token"].asString()
        turnOn(guest, "13", expect = 400)
        assertEquals(0, links.count())
    }

    @Test
    fun refreshesTokenAndAsksToReconnect() {
        val owner = login(21)
        val friend = login(22)
        val gid = group(owner, friend)
        friends[21] = listOf(22)
        turnOn(owner, "21"); turnOn(friend, "22")
        val nid = notice(gid, owner)

        // 시간이 지나 만료된 토큰은 미리 갱신
        links.findAll().first { it.accessToken == "at-21" }.let { it.accessExpiresAt = Instant.now(); links.save(it) }
        sendPost(owner, nid, userId(friend))
        assertEquals("new-21", sent[0].from)

        // 갱신까지 거절되면 다시 연결해 달라고 표시
        expiredTokens += "new-21"
        refreshStatus = 400
        sendPost(owner, nid, userId(friend), expect = 400)
        assertTrue(status(owner)["expired"].asBoolean())
        turnOn(owner, "21")
        assertFalse(status(owner)["expired"].asBoolean())
    }

    @Test
    fun tellsWhyItFailed() {
        val owner = login(31)
        val friend = login(32)
        val gid = group(owner, friend)
        friends[31] = listOf(32)
        turnOn(owner, "31"); turnOn(friend, "32")
        val nid = notice(gid, owner)
        sendError = -532
        assertTrue("다 썼어요" in sendPost(owner, nid, userId(friend), expect = 400)["message"].asString())
    }
}
