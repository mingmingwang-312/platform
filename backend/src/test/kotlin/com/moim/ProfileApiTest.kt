package com.moim

import com.moim.auth.KakaoClient
import com.moim.auth.KakaoProfile
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 닉네임, 한 줄 소개, 모임별 닉네임. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProfileApiTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper
    @MockitoBean lateinit var kakao: KakaoClient

    private fun call(method: HttpMethod, url: String, token: String? = null, body: String? = null, expect: Int = 200): JsonNode {
        val res = mockMvc.request(method, url) {
            if (body != null) { contentType = MediaType.APPLICATION_JSON; content = body }
            if (token != null) header("Authorization", "Bearer $token")
        }.andExpect { status { isEqualTo(expect) } }.andReturn().response
        return objectMapper.readTree(res.getContentAsString(Charsets.UTF_8).ifEmpty { "null" })
    }

    private fun get(url: String, token: String) = call(HttpMethod.GET, url, token)
    private fun guest(name: String) = call(HttpMethod.POST, "/api/auth/guest", body = """{"name":"$name"}""", expect = 201)["token"].asString()

    @Test
    fun bio() {
        val token = guest("소개")
        assertTrue(get("/api/me", token)["bio"].isNull)
        val saved = call(HttpMethod.PATCH, "/api/me", token, """{"name":"새이름","bio":"  볼링   좋아해요 "}""")
        assertEquals("새이름", saved["name"].asString())
        assertEquals("볼링 좋아해요", saved["bio"].asString())
        // 이름만 보내면(예전 화면) 소개는 그대로
        assertEquals("볼링 좋아해요", call(HttpMethod.PATCH, "/api/me", token, """{"name":"또바꿈"}""")["bio"].asString())
        call(HttpMethod.PATCH, "/api/me", token, """{"bio":"${"가".repeat(31)}"}""", expect = 400)
        // 비우면 지워진다
        val cleared = call(HttpMethod.PATCH, "/api/me", token, """{"bio":""}""")
        assertTrue(cleared["bio"].isNull)
        assertEquals("또바꿈", cleared["name"].asString())
    }

    @Test
    fun groupNickname() {
        val owner = guest("민지")
        val sua = guest("수아")
        call(HttpMethod.PATCH, "/api/me", sua, """{"bio":"주말마다 볼링"}""")
        val groups = listOf("볼링", "러닝").map { call(HttpMethod.POST, "/api/groups", owner, """{"name":"$it"}""", expect = 201) }
        val (bowling, running) = groups.map { it["id"].asLong() }
        groups.forEach { call(HttpMethod.POST, "/api/invites/${it["inviteCode"].asString()}/join", sua) }

        val updated = call(HttpMethod.PUT, "/api/groups/$bowling/profile", sua, """{"nickname":"스트라이크"}""")
        assertEquals("스트라이크", updated["myNickname"].asString())
        assertTrue(get("/api/groups/$running", sua)["myNickname"].isNull)

        // 글, 댓글, 멤버 목록에 모임별 닉네임. 다른 모임과 내 기본 닉네임은 그대로
        val post = call(HttpMethod.POST, "/api/groups/$bowling/posts", sua, """{"body":"안녕"}""", expect = 201)
        assertEquals("스트라이크", post["author"]["user"]["name"].asString())
        assertEquals("주말마다 볼링", post["author"]["user"]["bio"].asString())
        val other = call(HttpMethod.POST, "/api/groups/$running/posts", sua, """{"body":"안녕"}""", expect = 201)
        assertEquals("수아", other["author"]["user"]["name"].asString())
        val comment = call(HttpMethod.POST, "/api/posts/${post["id"].asLong()}/comments", sua, """{"body":"댓글"}""", expect = 201)
        assertEquals("스트라이크", comment["author"]["user"]["name"].asString())
        fun names(gid: Long) = get("/api/groups/$gid/members", owner)["members"].toList().map { it["user"]["name"].asString() }
        assertEquals(listOf("민지", "스트라이크"), names(bowling))
        assertEquals(listOf("민지", "수아"), names(running))
        assertEquals("수아", get("/api/me", sua)["name"].asString())

        // 참석 명단
        val notice = call(HttpMethod.POST, "/api/groups/$bowling/posts", owner,
            """{"type":"NOTICE","title":"정모","eventAt":"2099-12-21T19:00","attendanceEnabled":true}""", expect = 201)["id"].asLong()
        call(HttpMethod.PUT, "/api/posts/$notice/attendance", sua, """{"status":"GOING"}""")
        assertTrue(get("/api/posts/$notice/attendance", owner)["going"].any { it["user"]["name"].asString() == "스트라이크" })

        // 태그는 모임 닉네임으로, 알림에도 모임 닉네임
        call(HttpMethod.POST, "/api/groups/$bowling/posts", owner, """{"body":"@스트라이크 와요?"}""", expect = 201)
        assertTrue(get("/api/notifications", sua).any { it["type"].asString() == "MENTION" })
        call(HttpMethod.POST, "/api/groups/$bowling/posts", sua, """{"body":"@민지 가요"}""", expect = 201)
        val noti = get("/api/notifications", owner).first { it["type"].asString() == "MENTION" }
        assertTrue(noti["text"].asString().startsWith("스트라이크님이"))
        assertEquals("스트라이크", noti["actor"]["name"].asString())

        // 너무 길면 안 되고, 멤버가 아니면 못 바꾸고, 비우면 기본 닉네임으로
        call(HttpMethod.PUT, "/api/groups/$bowling/profile", sua, """{"nickname":"${"가".repeat(21)}"}""", expect = 400)
        call(HttpMethod.PUT, "/api/groups/$bowling/profile", guest("남"), """{"nickname":"침입"}""", expect = 403)
        assertTrue(call(HttpMethod.PUT, "/api/groups/$bowling/profile", sua, """{"nickname":" "}""")["myNickname"].isNull)
        assertEquals(listOf("민지", "수아"), names(bowling))
    }

    @Test
    fun groupBio() {
        val owner = guest("민지")
        call(HttpMethod.PATCH, "/api/me", owner, """{"bio":"기본 소개"}""")
        val (bowling, running) = listOf("볼링", "러닝").map { call(HttpMethod.POST, "/api/groups", owner, """{"name":"$it"}""", expect = 201)["id"].asLong() }
        fun shown(gid: Long) = get("/api/groups/$gid/members", owner)["members"][0]["user"].let { it["name"].asString() to it["bio"].asString() }

        // 소개만 따로 정하면 닉네임은 기본 그대로
        assertEquals("밍밍왕 #kr1", call(HttpMethod.PUT, "/api/groups/$bowling/profile", owner, """{"nickname":"","bio":"밍밍왕 #kr1"}""")["myBio"].asString())
        assertEquals("민지" to "밍밍왕 #kr1", shown(bowling))
        assertEquals("민지" to "기본 소개", shown(running))
        assertEquals("기본 소개", get("/api/me", owner)["bio"].asString())

        call(HttpMethod.PUT, "/api/groups/$bowling/profile", owner, """{"bio":"${"가".repeat(31)}"}""", expect = 400)
        assertTrue(call(HttpMethod.PUT, "/api/groups/$bowling/profile", owner, """{"nickname":"","bio":" "}""")["myBio"].isNull)
        assertEquals("민지" to "기본 소개", shown(bowling))
    }

    @Test
    fun kakaoLoginKeepsEditedName() {
        `when`(kakao.fetchProfile("code", "uri")).thenReturn(KakaoProfile(777, "카카오이름", null))
        fun login() = call(HttpMethod.POST, "/api/auth/kakao", body = """{"code":"code","redirectUri":"uri"}""")
        val first = login()
        assertEquals("카카오이름", first["user"]["name"].asString())
        call(HttpMethod.PATCH, "/api/me", first["token"].asString(), """{"name":"내가정한이름"}""")
        assertEquals("내가정한이름", login()["user"]["name"].asString())
    }
}
