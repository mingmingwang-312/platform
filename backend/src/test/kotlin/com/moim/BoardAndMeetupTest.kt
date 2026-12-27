package com.moim

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpMethod
import org.springframework.http.HttpMethod.DELETE
import org.springframework.http.HttpMethod.GET
import org.springframework.http.HttpMethod.POST
import org.springframework.http.HttpMethod.PUT
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 게시판 방, 소모임, 방 연결. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BoardAndMeetupTest {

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

    private fun board(token: String, name: String) =
        call(POST, "/api/groups", token, """{"name":"$name","board":true,"capacity":5,"autoEndAt":"2099-01-01T00:00"}""", 201)

    private fun join(g: JsonNode, token: String) = call(POST, "/api/invites/${g["inviteCode"].asString()}/join", token)
    private fun meetup(boardId: Long, token: String, name: String, extra: String = "", expect: Int = 201) =
        call(POST, "/api/groups/$boardId/meetups", token, """{"name":"$name"$extra}""", expect)
    private fun names(boardId: Long, token: String) = call(GET, "/api/groups/$boardId/meetups", token).toList().map { it["name"].asString() }
    private fun link(token: String, vararg ids: Long, expect: Int = 200) = call(POST, "/api/links", token, """{"groupIds":${ids.toList()}}""", expect)
    private val dated = ""","eventAt":"2099-01-02T18:00","placeName":"강남역 볼링장","capacity":3"""

    @Test
    fun boardHasNoEndAndOnlyBoardsOpenMeetups() {
        val (owner, _) = guest("방장")
        val (member, _) = guest("멤버")
        val b = board(owner, "B방")
        val id = b["id"].asLong()
        assertTrue(b["board"].asBoolean())
        assertTrue(b["capacity"].isNull && b["autoEndAt"].isNull)
        call(POST, "/api/groups/$id/end", owner, expect = 400)

        // 게시판에 일정 공지가 있어도 들어온 사람이 저절로 참석으로 체크되지 않는다
        call(POST, "/api/groups/$id/posts", owner, """{"type":"NOTICE","title":"정모","eventAt":"2099-05-01T18:00","attendanceEnabled":true}""", 201)
        assertFalse(join(b, member)["attending"].asBoolean())

        // 연결된 방이 없으면 켜서 보내도 우리 방에만 올라간다. 날짜 없이도 열 수 있다.
        assertFalse(meetup(id, member, "번개", ""","shared":true""")["shared"].asBoolean())
        meetup(id, member, "지난 모임", ""","eventAt":"2020-01-02T18:00"""", 400)
        val normal = call(POST, "/api/groups", owner, """{"name":"그냥 모임"}""", 201)
        assertFalse(normal["board"].asBoolean())
        meetup(normal["id"].asLong(), owner, "안 됨", expect = 400)
        val (stranger, _) = guest("남")
        meetup(id, stranger, "안 됨", expect = 403)
        call(GET, "/api/groups/$id/meetups", stranger, expect = 403)
    }

    @Test
    fun meetupIsShownToLinkedRoomsOnlyWhenShared() {
        val (owner, _) = guest("방장")
        val (subin, _) = guest("수빈")
        val (minjae, minjaeId) = guest("민재")
        val (both, bothId) = guest("서연")
        val (carol, _) = guest("다인")
        val (a, b, c) = listOf("A방", "B방", "C방").map { board(owner, it) }
        val (aid, bid, cid) = listOf(a, b, c).map { it["id"].asLong() }
        join(b, subin); join(a, minjae); join(a, both); join(b, both); join(c, carol)
        link(owner, aid, bid)
        assertEquals(listOf("A방"), call(GET, "/api/groups/$bid", subin)["linkedRooms"].toList().map { it.asString() })

        val m = meetup(bid, subin, "토요일 볼링", "$dated,\"shared\":true")
        val mid = m["id"].asLong()
        meetup(bid, subin, "우리끼리")
        assertEquals("B방", m["boardName"].asString())
        assertEquals(listOf("우리끼리", "토요일 볼링"), names(bid, subin))
        assertEquals(listOf("토요일 볼링"), names(aid, minjae))
        assertEquals(emptyList<String>(), names(cid, carol))

        // 참여 전에는 요약만 보이고 모임방 안은 못 본다. 연결되지 않은 방 사람은 있는지도 모른다.
        val preview = call(GET, "/api/meetups/$mid", minjae)
        assertEquals("B방", preview["fromRoom"].asString())
        assertEquals(1, preview["going"].asInt())
        assertEquals("강남역 볼링장", preview["placeName"].asString())
        assertTrue(preview["inviteCode"] == null)
        call(GET, "/api/groups/$mid", minjae, expect = 403)
        call(GET, "/api/groups/$mid/members", minjae, expect = 403)
        call(GET, "/api/meetups/$mid", carol, expect = 404)
        call(POST, "/api/meetups/$mid/join", carol, expect = 404)

        // 참여하면 그 소모임에만 들어간다
        assertTrue(call(POST, "/api/meetups/$mid/join", minjae)["attending"].asBoolean())
        call(POST, "/api/meetups/$mid/join", both)
        call(GET, "/api/groups/$mid", minjae)
        call(GET, "/api/groups/$bid", minjae, expect = 403)

        // 명단: 다른 방에서 온 사람만 방 이름이 붙고, 두 방에 다 있으면 붙지 않는다
        val postId = call(GET, "/api/groups/$mid", subin)["next"]["postId"].asLong()
        val rooms = call(GET, "/api/posts/$postId/attendance", subin)["going"].toList().associate { it["user"]["id"].asLong() to it["room"] }
        assertEquals("A방", rooms.getValue(minjaeId).asString())
        assertTrue(rooms.getValue(bothId).isNull)
        assertEquals(3, rooms.size)
        assertEquals(1, call(GET, "/api/groups/$mid/members", subin)["members"].toList().count { !it["room"].isNull })

        // 연결을 풀었다가 다른 방과 연결해도 예전 소모임이 새 방에 보이지 않는다. 들어온 사람은 남는다.
        val linkId = call(GET, "/api/links", owner)[0]["linkId"].asString()
        call(PUT, "/api/links/$linkId", owner, """{"groupIds":[$aid,$cid]}""")
        assertEquals(emptyList<String>(), names(aid, both))
        call(DELETE, "/api/links/$linkId", owner)
        link(owner, bid, cid)
        assertEquals(emptyList<String>(), names(cid, carol))
        call(GET, "/api/groups/$mid", minjae)

        // 게시판 방을 지워도 소모임은 남는다
        call(DELETE, "/api/groups/$bid", owner, expect = 204)
        assertTrue(call(GET, "/api/groups/$mid", minjae)["boardName"].isNull)
        assertTrue(call(GET, "/api/links", owner).toList().all { it["linkId"].isNull })
    }

    @Test
    fun boardManagersCanDeleteMeetupsOpenedThere() {
        val (owner, _) = guest("방장")
        val (manager, managerId) = guest("부방장")
        val (host, _) = guest("수빈")
        val (member, _) = guest("멤버")
        val (aManager, aManagerId) = guest("A방 부방장")
        val a = board(owner, "A방")
        val b = board(owner, "B방")
        val bid = b["id"].asLong()
        val aid = a["id"].asLong()
        join(b, manager); join(b, host); join(b, member); join(a, aManager)
        link(owner, aid, bid)
        call(PUT, "/api/groups/$aid/members/$aManagerId/role", owner, """{"role":"MANAGER"}""", 204)
        call(PUT, "/api/groups/$bid/members/$managerId/role", owner, """{"role":"MANAGER"}""", 204)
        fun open() = meetup(bid, host, "토요일 볼링", "$dated,\"shared\":true")["id"].asLong()
        fun canDelete(token: String, board: Long = bid) = call(GET, "/api/groups/$board/meetups", token)[0]["canDelete"].asBoolean()
        val first = open()
        assertTrue(canDelete(owner) && canDelete(manager) && canDelete(host))
        assertFalse(canDelete(member) || canDelete(aManager, aid))
        call(DELETE, "/api/groups/$first", member, expect = 403)
        call(DELETE, "/api/groups/$first", aManager, expect = 403)
        call(DELETE, "/api/groups/$first", manager, expect = 204)
        assertEquals(emptyList<String>(), names(bid, host) + names(aid, aManager))
        // 부방장 권한은 소모임에만 닿고, 게시판 방 자체는 방장만 지운다
        call(DELETE, "/api/groups/$bid", manager, expect = 403)
        val mid = open()
        // 참여하지 않은 게시판 방장은 지울 수만 있고, 소모임 안은 여전히 못 본다
        call(GET, "/api/groups/$mid", owner, expect = 403)
        call(DELETE, "/api/groups/$mid", owner, expect = 204)
        assertEquals(emptyList<String>(), names(bid, host))
        call(GET, "/api/groups/$bid", host)
    }

    @Test
    fun onlyMyOwnBoardsCanBeLinked() {
        val (owner, _) = guest("방장")
        val (other, otherId) = guest("다른 방장")
        val (a, b, c, d) = listOf("A방", "B방", "C방", "동네").map { board(owner, it)["id"].asLong() }
        val theirs = board(other, "남의 방")["id"].asLong()
        link(owner, a, expect = 400)
        link(owner, a, theirs, expect = 403)
        link(owner, a, b)
        link(owner, c, b, expect = 400) // 한 방은 한 연결에만
        val rooms = link(owner, c, d).toList().associate { it["id"].asLong() to it["linkId"].asString() }
        assertEquals(rooms[a], rooms[b])
        assertEquals(rooms[c], rooms[d])
        assertTrue(rooms[a] != rooms[c])
        call(PUT, "/api/links/${rooms[a]}", other, """{"groupIds":[$theirs]}""", 404)
        call(DELETE, "/api/links/${rooms[a]}", other, expect = 404)

        // 방장을 넘기면 그 방의 연결이 풀린다
        val invite = call(GET, "/api/groups/$a", owner)
        join(invite, other)
        call(PUT, "/api/groups/$a/members/$otherId/role", owner, """{"role":"OWNER"}""", 204)
        val after = call(GET, "/api/links", owner).toList().associate { it["id"].asLong() to it["linkId"] }
        assertTrue(after.getValue(b).isNull)
        assertEquals(rooms[c], after.getValue(c).asString())
    }
}
