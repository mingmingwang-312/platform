package com.moim

import com.moim.auth.KakaoApiException
import com.moim.auth.KakaoClient
import com.moim.auth.KakaoProfile
import com.moim.auth.KakaoTokens
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.never
import org.mockito.Mockito.reset
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.multipart
import org.springframework.test.web.servlet.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 회원 탈퇴: 이 사람에 대한 기록이 어느 테이블에도 남지 않고, 다른 사람의 모임은 그대로여야 한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WithdrawTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper
    @Autowired lateinit var jdbc: JdbcTemplate
    @MockitoBean lateinit var kakao: KakaoClient

    private fun call(method: HttpMethod, url: String, token: String? = null, body: String? = null, expect: Int = 200): JsonNode {
        val res = mockMvc.request(method, url) {
            if (body != null) { contentType = MediaType.APPLICATION_JSON; content = body }
            if (token != null) header("Authorization", "Bearer $token")
        }.andExpect { status { isEqualTo(expect) } }.andReturn().response
        return objectMapper.readTree(res.getContentAsString(Charsets.UTF_8).ifEmpty { "null" })
    }

    private fun post(url: String, token: String, body: String, expect: Int = 201) = call(HttpMethod.POST, url, token, body, expect)
    private fun guest(name: String) = call(HttpMethod.POST, "/api/auth/guest", body = """{"name":"$name"}""", expect = 201)["token"].asString()
    private fun id(token: String) = call(HttpMethod.GET, "/api/me", token)["id"].asLong()
    private fun withdraw(token: String, body: String = "{}", expect: Int = 204) = post("/api/me/withdraw", token, body, expect)

    private fun upload(token: String): String {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3)
        val res = mockMvc.multipart("/api/uploads") {
            file(MockMultipartFile("images", "a.png", "image/png", png))
            header("Authorization", "Bearer $token")
        }.andReturn().response
        return objectMapper.readTree(res.contentAsString)["urls"][0].asString()
    }

    /** 사용자 번호가 들어가는 모든 칸을 DB에서 찾아 남은 줄이 있는지 센다. 새 테이블이 생겨도 빠뜨리지 않는다. */
    private fun traces(userId: Long): Map<String, Int> {
        val columns = jdbc.queryForList(
            "select table_name, column_name from information_schema.columns where table_schema = 'PUBLIC' and data_type = 'BIGINT'",
        ).map { it["TABLE_NAME"].toString() to it["COLUMN_NAME"].toString() }
            .filter { (t, c) -> c in setOf("USER_ID", "AUTHOR_ID", "ACTOR_ID", "SENDER_ID", "RECEIVER_ID") || (t == "USERS" && c == "ID") }
        assertTrue(columns.size >= 14, columns.toString())
        return columns.associate { (t, c) -> "$t.$c" to jdbc.queryForObject("select count(*) from $t where $c = $userId", Int::class.java)!! }.filterValues { it > 0 }
    }

    @Test
    fun guestLeavesNothingBehind() {
        val me = guest("떠나는사람")
        val friend = guest("남는사람")
        val myId = id(me)
        val shared = post("/api/groups", me, """{"name":"같이"}""")
        val gid = shared["id"].asLong()
        post("/api/invites/${shared["inviteCode"].asString()}/join", friend, "{}", 200)
        val icon = upload(me)
        val alone = post("/api/groups", me, """{"name":"혼자","icon":"$icon"}""")["id"].asLong()

        val photo = upload(me)
        val reused = upload(me)
        val mine = post("/api/groups/$gid/posts", me, """{"body":"@남는사람 안녕","imageUrls":["$photo","$reused"]}""")["id"].asLong()
        post("/api/posts/$mine/comments", friend, """{"body":"내 글에 달린 댓글"}""")
        val theirs = post("/api/groups/$gid/posts", friend, """{"body":"@떠나는사람 안녕","imageUrls":["$reused"],"eventAt":"2099-01-01T19:00","attendanceEnabled":true,"companionsAllowed":true,"pollOptions":["가","나"]}""")
        val pid = theirs["id"].asLong()
        val parent = post("/api/posts/$pid/comments", me, """{"body":"원 댓글"}""")["id"].asLong()
        post("/api/posts/$pid/comments", friend, """{"body":"답글","parentId":$parent}""")
        val kept = post("/api/posts/$pid/comments", friend, """{"body":"남는 댓글"}""")["id"].asLong()
        post("/api/posts/$pid/comments", me, """{"body":"내 답글","parentId":$kept}""")
        call(HttpMethod.POST, "/api/posts/$pid/like", me, expect = 204)
        call(HttpMethod.PUT, "/api/posts/$pid/vote", me, """{"optionId":${theirs["poll"]["options"][0]["id"].asLong()}}""")
        call(HttpMethod.PUT, "/api/posts/$pid/attendance", me, """{"status":"GOING"}""")
        call(HttpMethod.PUT, "/api/posts/$pid/companions", me, """{"names":["동반인"]}""")
        post("/api/groups/$gid/members/${id(friend)}/message", me, """{"body":"안내"}""", expect = 201)
        jdbc.update("insert into push_subscriptions(user_id, endpoint, p256dh, auth, created_at) values (?, 'https://p.test/1', 'k', 'a', now())", myId)
        call(HttpMethod.POST, "/api/auth/handoff", me)
        assertTrue(traces(myId).size >= 10, traces(myId).toString())

        withdraw(me)

        assertEquals(emptyMap(), traces(myId))
        call(HttpMethod.GET, "/api/me", me, expect = 401)
        assertEquals(0, jdbc.queryForObject("select count(*) from meetup_groups where id = $alone", Int::class.java))
        // 모임은 남은 사람이 방장으로 이어받고, 그 사람의 글과 댓글은 그대로다
        assertEquals("OWNER", call(HttpMethod.GET, "/api/groups/$gid", friend)["myRole"].asString())
        assertEquals(listOf(pid), call(HttpMethod.GET, "/api/groups/$gid/posts", friend).toList().map { it["id"].asLong() })
        val comments = call(HttpMethod.GET, "/api/posts/$pid/comments", friend).toList()
        assertEquals(listOf(kept), comments.map { it["id"].asLong() })
        assertEquals(0, comments[0]["replies"].size())
        call(HttpMethod.GET, "/api/notifications", friend)
        call(HttpMethod.GET, "/api/posts/$pid/attendance", friend)
        // 내 글에만 있던 사진은 파일까지 지우고, 다른 글에서도 쓰는 사진은 남긴다
        mockMvc.request(HttpMethod.GET, photo).andExpect { status { isNotFound() } }
        mockMvc.request(HttpMethod.GET, icon).andExpect { status { isNotFound() } }
        mockMvc.request(HttpMethod.GET, reused).andExpect { status { isOk() } }
    }

    @Test
    fun kakaoUserConfirmsAndIsUnlinked() {
        `when`(kakao.fetchProfile("in", "x")).thenReturn(KakaoProfile(901, "카카오", null))
        val me = call(HttpMethod.POST, "/api/auth/kakao", body = """{"code":"in","redirectUri":"x"}""")["token"].asString()
        val myId = id(me)
        fun confirm(code: String, kakaoId: Long) =
            `when`(kakao.authorize(code, "x")).thenReturn(KakaoTokens("at-$kakaoId", 100, null, emptySet()) to KakaoProfile(kakaoId, null, null))

        withdraw(me, expect = 400) // 카카오 확인 없이는 안 된다
        confirm("other", 902)
        withdraw(me, """{"code":"other","redirectUri":"x"}""", 409)
        verify(kakao, never()).unlink("at-902")

        // 연결 끊기에 실패하면 계정도 그대로 남는다
        confirm("ok", 901)
        doThrow(KakaoApiException(500, null, "down")).`when`(kakao).unlink("at-901")
        withdraw(me, """{"code":"ok","redirectUri":"x"}""", 400)
        assertEquals(myId, id(me))

        reset(kakao)
        confirm("ok", 901)
        withdraw(me, """{"code":"ok","redirectUri":"x"}""")
        verify(kakao).unlink("at-901")
        assertEquals(emptyMap(), traces(myId))
    }
}
