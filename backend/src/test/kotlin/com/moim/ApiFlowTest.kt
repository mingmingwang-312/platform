package com.moim

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.multipart
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiFlowTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper

    private val png = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 0x49, 0x48, 0x44, 0x52,
    )

    private fun json(r: ResultActionsDsl): JsonNode = objectMapper.readTree(r.andReturn().response.contentAsString)

    private fun guest(name: String): String =
        json(mockMvc.post("/api/auth/guest") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"name":"$name"}"""
        }.andExpect { status { isCreated() } })["token"].asString()

    private fun postJson(url: String, token: String, body: String = "{}") = mockMvc.post(url) {
        contentType = MediaType.APPLICATION_JSON
        content = body
        header("Authorization", "Bearer $token")
    }

    private fun putJson(url: String, token: String, body: String) = mockMvc.put(url) {
        contentType = MediaType.APPLICATION_JSON
        content = body
        header("Authorization", "Bearer $token")
    }

    private fun getAuth(url: String, token: String) = mockMvc.get(url) { header("Authorization", "Bearer $token") }

    @Test
    fun meetupFlow() {
        val minji = guest("민지")
        val jihoon = guest("지훈")
        val sua = guest("수아")
        val dd = guest("ㅇㅇ")

        // 로그인 없이 모임 만들기는 401
        mockMvc.post("/api/groups") { contentType = MediaType.APPLICATION_JSON; content = "{}" }
            .andExpect { status { isUnauthorized() } }

        // 정원은 100명까지
        postJson("/api/groups", minji, """{"name":"볼링","capacity":150}""").andExpect { status { isBadRequest() } }

        val group = json(postJson("/api/groups", minji, """{"name":"강남 볼링 소모임","intro":"초보 환영","capacity":3,"autoEndAt":"2099-12-28T23:59"}""")
            .andExpect { status { isCreated() } })
        val gid = group["id"].asLong()
        val code = group["inviteCode"].asString()
        assertEquals("OWNER", group["myRole"].asString())

        // 일정 공지 (방장)
        val notice = json(postJson("/api/groups/$gid/posts", minji, """
            {"type":"NOTICE","title":"12월 연말 볼링","body":"레인 4개 예약","eventAt":"2099-12-21T19:00",
             "places":[{"label":"1차","name":"강남 볼링장","address":"서울 강남구 테헤란로 1"},{"label":"2차","name":"고깃집"}],
             "attendanceEnabled":true}
        """.trimIndent()).andExpect { status { isCreated() } })
        val nid = notice["id"].asLong()
        assertEquals(1, notice["attendance"]["going"].asInt())

        // 초대 링크 미리보기는 로그인 없이 볼 수 있음
        val preview = json(mockMvc.get("/api/invites/$code").andExpect { status { isOk() } })
        assertEquals("강남 볼링 소모임", preview["name"].asString())
        assertEquals("강남 볼링장", preview["next"]["placeName"].asString())

        // 링크로 들어오면 참석 체크
        val joined = json(postJson("/api/invites/$code/join", jihoon).andExpect { status { isOk() } })
        assertEquals("ACTIVE", joined["status"].asString())
        assertTrue(joined["attending"].asBoolean())
        postJson("/api/invites/$code/join", sua)
        // 정원(3) 다 참 → 네 번째는 들어오지만 참석 체크는 안 됨
        val fourth = json(postJson("/api/invites/$code/join", dd))
        assertEquals(false, fourth["attending"].asBoolean())
        putJson("/api/posts/$nid/attendance", dd, """{"status":"GOING"}""").andExpect { status { isConflict() } }

        // 못 가요 → 자리 생김 → 참석 가능
        putJson("/api/posts/$nid/attendance", sua, """{"status":"NOT_GOING"}""").andExpect { status { isOk() } }
        putJson("/api/posts/$nid/attendance", dd, """{"status":"GOING"}""")
            .andExpect { status { isOk() }; jsonPath("$.attendance.going") { value(3) } }

        // 멤버는 공지를 못 올림
        postJson("/api/groups/$gid/posts", sua, """{"type":"NOTICE","title":"x"}""").andExpect { status { isForbidden() } }

        // 사진 + @태그 게시글
        val urls = json(mockMvc.multipart("/api/uploads") {
            file(MockMultipartFile("images", "a.png", "image/png", png))
            header("Authorization", "Bearer $jihoon")
        }.andExpect { status { isCreated() } })["urls"]
        val photoPost = json(postJson("/api/groups/$gid/posts", jihoon,
            """{"body":"@수아 볼링공 가져와도 된대요","imageUrls":["${urls[0].asString()}"]}""").andExpect { status { isCreated() } })
        val mentionFeed = json(getAuth("/api/groups/$gid/posts?filter=mention", sua))
        assertEquals(photoPost["id"].asLong(), mentionFeed[0]["id"].asLong())
        assertEquals(1, json(getAuth("/api/groups/$gid/posts?filter=photo", sua)).size())
        val suaNotes = json(getAuth("/api/notifications", sua))
        assertTrue(suaNotes.any { it["type"].asString() == "MENTION" })

        // 투표 (방장)
        val poll = json(postJson("/api/groups/$gid/posts", minji, """{"type":"POLL","title":"2차 어디로?","pollOptions":["고깃집","호프집"]}"""))
        val opt = poll["poll"]["options"][0]["id"].asLong()
        putJson("/api/posts/${poll["id"].asLong()}/vote", sua, """{"optionId":$opt}""")
            .andExpect { jsonPath("$.poll.voters") { value(1) }; jsonPath("$.poll.myOptionId") { value(opt) } }

        // 댓글
        val pid = photoPost["id"].asLong()
        val c1 = json(postJson("/api/posts/$pid/comments", sua, """{"body":"좋아요!"}""").andExpect { status { isCreated() } })
        // 대댓글, 대댓글의 대댓글은 같은 원 댓글 아래로
        val r1 = json(postJson("/api/posts/$pid/comments", jihoon, """{"body":"고마워요","parentId":${c1["id"].asLong()}}"""))
        postJson("/api/posts/$pid/comments", dd, """{"body":"저도요","parentId":${r1["id"].asLong()}}""").andExpect { status { isCreated() } }
        val tree = json(getAuth("/api/posts/$pid/comments", sua))
        assertEquals(1, tree.size())
        assertEquals(2, tree[0]["replies"].size())
        assertTrue(json(getAuth("/api/notifications", sua)).any { it["text"].asString().contains("답글") })
        // 원 댓글을 지우면 답글도 같이
        mockMvc.delete("/api/comments/${c1["id"].asLong()}") { header("Authorization", "Bearer $sua") }.andExpect { status { isNoContent() } }
        assertEquals(0, json(getAuth("/api/posts/$pid/comments", sua)).size())

        // 게시글: 사진 + 글 + 투표 함께
        val mixed = json(postJson("/api/groups/$gid/posts", sua,
            """{"body":"이번 주 사진, 다음엔 어디?","title":"다음 장소","imageUrls":["${urls[0].asString()}"],"pollOptions":["A","B"]}""").andExpect { status { isCreated() } })
        assertEquals(2, mixed["poll"]["options"].size())

        // 피드: 공지도 게시글로, 최신순. 공지/게시글 필터
        val all = json(getAuth("/api/groups/$gid/posts", sua))
        assertEquals(mixed["id"].asLong(), all[0]["id"].asLong())
        assertTrue(all.any { it["type"].asString() == "NOTICE" })
        assertTrue(json(getAuth("/api/groups/$gid/posts?filter=notice", sua)).all { it["type"].asString() == "NOTICE" })
        assertTrue(json(getAuth("/api/groups/$gid/posts?filter=post", sua)).none { it["type"].asString() == "NOTICE" })

        // 다음 일정 공지 → 이전 일정은 지난 일정으로
        postJson("/api/groups/$gid/posts", minji, """{"type":"NOTICE","title":"1월 신년 볼링","eventAt":"2100-01-11T18:00","attendanceEnabled":true}""")
        val archived = json(getAuth("/api/groups/$gid/notices?archived=true", minji))
        assertEquals(nid, archived[0]["id"].asLong())
        val g2 = json(getAuth("/api/groups/$gid", minji))
        assertEquals("1월 신년 볼링", g2["next"]["title"].asString())
        assertEquals(1, g2["notices"].size())

        // 승인 필요 모임
        val g3 = json(postJson("/api/groups", minji, """{"name":"러닝","approvalRequired":true}"""))
        val code3 = g3["inviteCode"].asString()
        assertEquals("PENDING", json(postJson("/api/invites/$code3/join", sua))["status"].asString())
        getAuth("/api/groups/${g3["id"].asLong()}", sua).andExpect { status { isForbidden() } }
        val members = json(getAuth("/api/groups/${g3["id"].asLong()}/members", minji))
        assertEquals(1, members["pending"].size())
        postJson("/api/groups/${g3["id"].asLong()}/members/${members["pending"][0]["user"]["id"].asLong()}/approve", minji)
            .andExpect { status { isNoContent() } }
        getAuth("/api/groups/${g3["id"].asLong()}", sua).andExpect { status { isOk() } }

        // 게스트에게 메시지
        val ddId = json(getAuth("/api/me", dd))["id"].asLong()
        postJson("/api/groups/$gid/members/$ddId/message", minji, """{"body":"누구신지 알려주세요","askProfile":true}""")
            .andExpect { status { isCreated() } }
        assertEquals(1, json(getAuth("/api/me/unread", dd))["messages"].asInt())

        // 모임 종료 → 지난 모임으로
        postJson("/api/groups/$gid/end", minji).andExpect { status { isNoContent() } }
        val mine = json(getAuth("/api/groups", minji))
        assertEquals(1, mine["ended"].size())
        postJson("/api/groups/$gid/posts", minji, """{"body":"x"}""").andExpect { status { isForbidden() } }
    }

    @Test
    fun guestRecovery() {
        val token = guest("복구")
        val gid = json(postJson("/api/groups", token, """{"name":"복구 모임","approvalRequired":false}""")
            .andExpect { status { isCreated() } })["id"].asLong()

        val code = json(getAuth("/api/me/recovery", token).andExpect { status { isOk() } })["code"].asString()
        assertEquals(10, code.length)
        // 다시 물어도 같은 코드
        assertEquals(code, json(getAuth("/api/me/recovery", token))["code"].asString())

        // 다른 브라우저에서 소문자·하이픈 섞어 넣어도 같은 계정으로 들어온다
        val typed = code.lowercase().chunked(5).joinToString("-")
        val res = json(mockMvc.post("/api/auth/recover") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"code":"$typed"}"""
        }.andExpect { status { isOk() } })
        assertEquals("복구", res["user"]["name"].asString())
        val newToken = res["token"].asString()
        getAuth("/api/groups/$gid", newToken).andExpect { status { isOk() } }

        // 틀린 코드
        mockMvc.post("/api/auth/recover") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"code":"AAAAAAAAAA"}"""
            header("X-Forwarded-For", "203.0.113.9")
        }.andExpect { status { isBadRequest() } }

        // 새 코드로 바꾸면 예전 코드는 못 쓴다
        val rotated = json(postJson("/api/me/recovery/rotate", newToken))["code"].asString()
        assertTrue(rotated != code)
        mockMvc.post("/api/auth/recover") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"code":"$code"}"""
        }.andExpect { status { isBadRequest() } }
    }

    @Test
    fun recoveryRateLimit() {
        repeat(10) {
            mockMvc.post("/api/auth/recover") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"code":"BBBBBBBBBB"}"""
                header("X-Forwarded-For", "198.51.100.7")
            }.andExpect { status { isBadRequest() } }
        }
        mockMvc.post("/api/auth/recover") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"code":"BBBBBBBBBB"}"""
            header("X-Forwarded-For", "198.51.100.7")
        }.andExpect { status { isTooManyRequests() } }
    }
}
