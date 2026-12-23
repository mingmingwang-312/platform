package com.moim

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpMethod
import org.springframework.http.HttpMethod.DELETE
import org.springframework.http.HttpMethod.GET
import org.springframework.http.HttpMethod.PATCH
import org.springframework.http.HttpMethod.POST
import org.springframework.http.HttpMethod.PUT
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 회비(송금 완료 → 입금 확인), 동반인, 달력, 글 삭제. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FeeAndCalendarTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper

    private fun call(method: HttpMethod, url: String, token: String? = null, body: String? = null, expect: Int = 200): JsonNode {
        val res = mockMvc.request(method, url) {
            if (body != null) { contentType = MediaType.APPLICATION_JSON; content = body }
            if (token != null) header("Authorization", "Bearer $token")
        }.andExpect { status { isEqualTo(expect) } }.andReturn().response
        return objectMapper.readTree(res.getContentAsString(Charsets.UTF_8).ifEmpty { "null" })
    }

    private fun guest(name: String) = call(POST, "/api/auth/guest", body = """{"name":"$name"}""", expect = 201).let { it["token"].asString() to it["user"]["id"].asLong() }

    private fun notice(extra: String) = """{"type":"NOTICE","title":"연말 볼링","eventAt":"2099-12-26T18:00","attendanceEnabled":true$extra}"""
    private val fee = ""","fee":{"amount":25000,"bank":"카카오뱅크","account":"3333-00-0000000","holder":"이지훈","payLink":"https://qr.kakaopay.com/abc"}"""

    @Test
    fun feeCompanionsAndCalendar() {
        val (owner, ownerId) = guest("지훈")
        val (subin, subinId) = guest("수빈")
        val (minjae, _) = guest("민재")
        val g = call(POST, "/api/groups", owner, """{"name":"강남 볼링","capacity":4}""", 201)
        val gid = g["id"].asLong()
        val post = call(POST, "/api/groups/$gid/posts", owner, notice(""","companionsAllowed":true$fee"""), 201)
        val p = "/api/posts/${post["id"].asLong()}"
        listOf(subin, minjae).forEach { call(POST, "/api/invites/${g["inviteCode"].asString()}/join", it) }

        // 동반인은 참석 인원·정원·회비에 같이 센다 (3명 참석 + 1명 = 정원 4)
        call(PUT, "$p/companions", subin, """{"names":["다인","준호"]}""", 409)
        val withFriend = call(PUT, "$p/companions", subin, """{"names":[" 다인 ",""]}""")
        assertEquals(4, withFriend["attendance"]["going"].asInt())
        assertEquals("다인", withFriend["attendance"]["myCompanions"][0].asString())
        assertEquals(50000, withFriend["fee"]["mine"]["amount"].asInt())
        assertEquals("WAITING", withFriend["fee"]["mine"]["status"].asString())

        // 동반인 이름은 방장과 데려오는 본인에게만, 인원은 모두에게 보인다
        fun companionsSeenBy(token: String) = call(GET, "$p/attendance", token).let { list ->
            assertEquals(4, list["goingCount"].asInt())
            val attendee = list["going"].single { it["user"]["id"].asLong() == subinId }
            assertEquals(1, attendee["companionCount"].asInt())
            attendee["companions"].toList().map { it.asString() }
        }
        assertEquals(listOf("다인"), companionsSeenBy(subin))
        assertEquals(listOf("다인"), companionsSeenBy(owner))
        assertEquals(emptyList<String>(), companionsSeenBy(minjae))

        // 송금 완료 → 취소 → 다시 송금 완료
        assertEquals("SENT", call(PUT, "$p/fee", subin, """{"sent":true}""")["fee"]["mine"]["status"].asString())
        assertEquals("WAITING", call(PUT, "$p/fee", subin, """{"sent":false}""")["fee"]["mine"]["status"].asString())
        call(PUT, "$p/fee", subin, """{"sent":true}""")

        // 회비 현황은 운영진에게만 보인다. 확인도 운영진만.
        val forMember = call(GET, "$p/attendance", minjae)
        assertTrue(forMember["feeTotal"].isNull)
        assertTrue(forMember["going"].toList().all { it["fee"].isNull })
        call(PUT, "$p/attendance/$subinId/fee", minjae, """{"confirmed":true}""", 403)
        val confirmed = call(PUT, "$p/attendance/$subinId/fee", owner, """{"confirmed":true}""")
        assertEquals(50000, confirmed["feeTotal"]["collected"].asInt())
        assertEquals(100000, confirmed["feeTotal"]["expected"].asInt())

        // 확인된 뒤에는 송금 완료를 취소해도 확인됨이 유지되고, 참석 기록을 지울 수 없다
        assertEquals("CONFIRMED", call(PUT, "$p/fee", subin, """{"sent":false}""")["fee"]["mine"]["status"].asString())
        call(PUT, "$p/attendance", subin, """{"status":null}""", 409)

        // 민재가 못 가서 자리가 나면 수빈이 한 명 더 데려오고, 늘어난 한 명 몫만 더 낸다
        call(PUT, "$p/attendance", minjae, """{"status":"NOT_GOING"}""")
        val more = call(PUT, "$p/companions", subin, """{"names":["다인","준호"]}""")["fee"]["mine"]
        assertEquals("WAITING", more["status"].asString())
        assertEquals(25000, more["amount"].asInt())

        // 못 가요: 동반인은 빠지고, 확인된 회비 기록은 남는다
        val gone = call(PUT, "$p/attendance", subin, """{"status":"NOT_GOING"}""")
        assertEquals(1, gone["attendance"]["going"].asInt())
        assertEquals(50000, call(GET, "$p/attendance", owner)["feeTotal"]["collected"].asInt())
        assertEquals(0, call(PUT, "$p/attendance/$subinId/fee", owner, """{"confirmed":false}""")["feeTotal"]["collected"].asInt())
        call(PUT, "$p/fee", subin, """{"sent":true}""", 400)
        call(PUT, "$p/attendance/$ownerId/fee", owner, """{"confirmed":true}""")

        // 수정: 링크를 빼거나 회비를 없앤다
        val edited = call(PATCH, p, owner, """{"companionsAllowed":false,"fee":{"amount":30000,"account":"1-2"}}""")
        assertTrue(edited["fee"]["payLink"].isNull)
        call(PUT, "$p/companions", owner, """{"names":["다인"]}""", 400)
        assertTrue(call(PATCH, p, owner, """{"clearFee":true}""")["fee"].isNull)

        // 달력: 내 모임의 일정만, 기간 안에서
        val month = "/api/calendar?from=2099-12-01&to=2100-01-01"
        val events = call(GET, month, subin)
        assertEquals("강남 볼링", events[0]["groupName"].asString())
        assertEquals("NOT_GOING", events[0]["myStatus"].asString())
        assertEquals(0, call(GET, "/api/calendar?from=2099-11-01&to=2099-12-01", subin).size())
        assertEquals(0, call(GET, month, guest("남").first).size())
        call(GET, "/api/calendar?from=2099-01-01&to=2100-01-01", subin, expect = 400)
    }

    @Test
    fun feeRules() {
        val (owner, _) = guest("지훈")
        val gid = call(POST, "/api/groups", owner, """{"name":"러닝"}""", 201)["id"].asLong()
        val url = "/api/groups/$gid/posts"
        listOf(
            """{"amount":0,"account":"1"}""",
            """{"amount":1000}""",
            """{"amount":1000,"account":"1","payLink":"https://kakaopay.com.evil.test/x"}""",
            """{"amount":1000,"account":"1","payLink":"https://qr.kakaopay.com@evil.test/x"}""",
            """{"amount":1000,"account":"1","payLink":"javascript:alert(1)"}""",
        ).forEach { call(POST, url, owner, notice(""","fee":$it"""), 400) }
        assertTrue(call(POST, url, owner, notice(""), 201)["fee"].isNull)
    }

    /** 방장·부방장은 모든 글을, 멤버는 자기 글만 삭제한다. */
    @Test
    fun deletePosts() {
        val (owner, _) = guest("지훈")
        val (manager, managerId) = guest("수빈")
        val (minjae, _) = guest("민재")
        val (haeun, _) = guest("하은")
        val g = call(POST, "/api/groups", owner, """{"name":"삭제 모임"}""", 201)
        val gid = g["id"].asLong()
        listOf(manager, minjae, haeun).forEach { call(POST, "/api/invites/${g["inviteCode"].asString()}/join", it) }
        call(PUT, "/api/groups/$gid/members/$managerId/role", owner, """{"role":"MANAGER"}""", 204)
        fun write(token: String, body: String = """{"type":"POST","body":"안녕하세요"}""") =
            "/api/posts/${call(POST, "/api/groups/$gid/posts", token, body, 201)["id"].asLong()}"

        val mine = write(minjae)
        assertTrue(call(GET, mine, minjae)["canEdit"].asBoolean())
        assertTrue(!call(GET, mine, haeun)["canEdit"].asBoolean())
        call(DELETE, mine, haeun, expect = 403)
        call(DELETE, mine, minjae, expect = 204)
        call(GET, mine, minjae, expect = 404)

        call(DELETE, write(minjae), manager, expect = 204)
        call(DELETE, write(owner), manager, expect = 204)

        // 참석·동반인·회비·댓글이 달린 공지도 같이 지워진다
        val notice = write(owner, notice(""","companionsAllowed":true$fee"""))
        call(PUT, "$notice/attendance", minjae, """{"status":"GOING"}""")
        call(PUT, "$notice/companions", minjae, """{"names":["다인"]}""")
        call(POST, "$notice/comments", minjae, """{"body":"갈게요"}""", 201)
        call(DELETE, notice, minjae, expect = 403)
        call(DELETE, notice, owner, expect = 204)
        assertEquals(0, call(GET, "/api/groups/$gid/posts", owner).size())
    }
}
