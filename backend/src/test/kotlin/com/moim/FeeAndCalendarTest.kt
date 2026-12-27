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

    /** 멤버도 게시글에 일정을 붙여 참석·동반인·회비를 받는다. */
    @Test
    fun memberPostWithEvent() {
        val (owner, _) = guest("지훈")
        val (subin, _) = guest("수빈")
        val (minjae, minjaeId) = guest("민재")
        val (haeun, _) = guest("하은")
        val g = call(POST, "/api/groups", owner, """{"name":"강남 볼링","capacity":4}""", 201)
        val gid = g["id"].asLong()
        val main = call(POST, "/api/groups/$gid/posts", owner, notice(""), 201)["id"].asLong()
        listOf(subin, minjae, haeun).forEach { call(POST, "/api/invites/${g["inviteCode"].asString()}/join", it) }
        fun write(extra: String, expect: Int = 201) = call(POST, "/api/groups/$gid/posts", subin,
            """{"type":"POST","body":"금요일에 저녁 먹어요","attendanceEnabled":true$extra}""", expect)
        val dated = ""","eventAt":"2099-12-18T19:00","places":[{"name":"을지로"}],"companionsAllowed":true$fee"""

        // 일정이 없으면 참석도 없고, 일정을 붙이면 쓴 사람이 참석으로 들어간다
        assertTrue(write("")["attendance"].isNull)
        val post = write(dated)
        val p = "/api/posts/${post["id"].asLong()}"
        assertEquals("GOING", post["attendance"]["myStatus"].asString())
        assertTrue(post["attendance"]["canManage"].asBoolean())

        // 모임의 다음 일정(공지)은 그대로 남는다
        assertEquals(main, call(GET, "/api/groups/$gid", subin)["next"]["postId"].asLong())
        assertTrue(!call(GET, "/api/posts/$main", owner)["archived"].asBoolean())

        // 모임 정원(4명)은 적용하지 않는다
        val joined = call(PUT, "$p/attendance", minjae, """{"status":"GOING"}""")
        assertTrue(joined["attendance"]["capacity"].isNull)
        assertTrue(!joined["attendance"]["canManage"].asBoolean())
        assertEquals(6, call(PUT, "$p/companions", minjae, """{"names":["가","나","다","라"]}""")["attendance"]["going"].asInt())
        call(PUT, "$p/fee", minjae, """{"sent":true}""")

        // 동반인 이름과 회비는 글쓴이와 방장만 보고, 입금도 이들만 확인한다
        fun seen(token: String) = call(GET, "$p/attendance", token).let { it["feeTotal"].isNull to it["going"].toList().sumOf { a -> a["companions"].size() } }
        assertEquals(false to 4, seen(subin))
        assertEquals(false to 4, seen(owner))
        assertEquals(true to 0, seen(haeun))
        call(PUT, "$p/attendance/$minjaeId/fee", haeun, """{"confirmed":true}""", 403)
        assertEquals(125000, call(PUT, "$p/attendance/$minjaeId/fee", subin, """{"confirmed":true}""")["feeTotal"]["collected"].asInt())
        call(PUT, "/api/posts/$main/attendance/$minjaeId/fee", subin, """{"confirmed":true}""", 403)

        // 달력에는 제목 대신 내용이 나온다
        val event = call(GET, "/api/calendar?from=2099-12-01&to=2100-01-01", haeun)[0]
        assertEquals("POST", event["type"].asString())
        assertEquals("금요일에 저녁 먹어요", event["title"].asString())

        // 게시글은 쓴 사람만 고치고, 일정이 바뀌면 참석하는 사람에게만 알린다
        fun alerts(token: String) = call(GET, "/api/notifications", token).toList().count { "일정을" in it["text"].asString() }
        call(PATCH, p, owner, """{"body":"바꿈"}""", 403)
        call(PATCH, p, subin, """{"body":" "}""", 400)
        call(PATCH, p, subin, """{"body":"토요일에 저녁 먹어요"}""")
        assertEquals(0, alerts(minjae))
        call(PATCH, p, subin, """{"eventAt":"2099-12-19T19:00"}""")
        assertEquals(listOf(1, 0, 0), listOf(alerts(minjae), alerts(haeun), alerts(subin)))

        // 모임을 나가면 참석에서 빠지고, 날짜가 지난 글은 참석을 닫는다
        call(POST, "/api/groups/$gid/leave", minjae, expect = 204)
        assertEquals(1, call(GET, p, subin)["attendance"]["going"].asInt())
        val past = write(""","eventAt":"2020-01-02T19:00"""")
        assertTrue(!past["attendance"]["open"].asBoolean())
        call(PUT, "/api/posts/${past["id"].asLong()}/attendance", haeun, """{"status":"GOING"}""", 400)
        assertTrue(call(PATCH, p, subin, """{"clearEvent":true,"clearFee":true}""")["attendance"].isNull)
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
