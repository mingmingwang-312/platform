package com.moim

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 모임 아이콘과 상단 공지. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GroupDisplayTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper

    private fun call(method: HttpMethod, url: String, token: String? = null, body: String? = null, expect: Int = 200): JsonNode {
        val res = mockMvc.request(method, url) {
            if (body != null) { contentType = MediaType.APPLICATION_JSON; content = body }
            if (token != null) header("Authorization", "Bearer $token")
        }.andExpect { status { isEqualTo(expect) } }.andReturn().response
        return objectMapper.readTree(res.getContentAsString(Charsets.UTF_8).ifEmpty { "null" })
    }

    private val owner by lazy { call(HttpMethod.POST, "/api/auth/guest", body = """{"name":"민지"}""", expect = 201)["token"].asString() }

    @Test
    fun icon() {
        val g = call(HttpMethod.POST, "/api/groups", owner, """{"name":"볼링","icon":"🎳"}""", 201)
        assertEquals("🎳", g["icon"].asString())
        val url = "/api/groups/${g["id"].asLong()}"
        assertEquals("🎳", call(HttpMethod.PUT, url, owner, """{"name":"볼링2"}""")["icon"].asString()) // 안 보내면 그대로
        assertEquals("🏃‍♀️", call(HttpMethod.PUT, url, owner, """{"name":"볼링2","icon":"🏃‍♀️"}""")["icon"].asString())
        assertEquals("/uploads/a.jpg", call(HttpMethod.PUT, url, owner, """{"name":"볼링2","icon":"/uploads/a.jpg"}""")["icon"].asString())
        listOf("https://evil.test/a.png", "/uploads/../x", "abc").forEach { call(HttpMethod.PUT, url, owner, """{"name":"볼링2","icon":"$it"}""", 400) }
        assertTrue(call(HttpMethod.PUT, url, owner, """{"name":"볼링2","icon":""}""")["icon"].isNull)
    }

    @Test
    fun pastNoticesLeaveTheTopBar() {
        val gid = call(HttpMethod.POST, "/api/groups", owner, """{"name":"러닝"}""", 201)["id"].asLong()
        val today = nowKst().toLocalDate()
        fun notice(title: String, extra: String) = call(HttpMethod.POST, "/api/groups/$gid/posts", owner,
            """{"type":"NOTICE","title":"$title","body":"","pinned":true,"archivePrevious":false$extra}""", 201)
        notice("어제 일정", ""","eventAt":"${today.minusDays(1)}T19:00"""")
        notice("오늘 일정", ""","eventAt":"${today}T00:00"""")
        notice("지난 투표", ""","pollOptions":["가","나"],"pollDeadline":"${today.minusDays(1)}T23:59"""")
        notice("기간 없음", "")
        val top = call(HttpMethod.GET, "/api/groups/$gid", owner)["notices"].toList().map { it["title"].asString() }
        assertEquals(setOf("오늘 일정", "기간 없음"), top.toSet())
        // 공지 모아 보기에는 그대로 남는다
        assertEquals(4, call(HttpMethod.GET, "/api/groups/$gid/notices", owner).size())
    }
}
