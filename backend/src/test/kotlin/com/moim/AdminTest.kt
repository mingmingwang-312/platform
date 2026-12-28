package com.moim

import com.moim.admin.AdminService
import com.moim.group.GroupRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpMethod
import org.springframework.http.HttpMethod.DELETE
import org.springframework.http.HttpMethod.GET
import org.springframework.http.HttpMethod.POST
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.multipart
import org.springframework.test.web.servlet.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 서비스 관리자의 전체 방 보기·지우기. 관리자 쪽은 서비스를 직접 불러 확인한다. */
@SpringBootTest(properties = ["moim.admin-user-ids=999999, 잘못된값"])
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper
    @Autowired lateinit var adminService: AdminService
    @Autowired lateinit var groups: GroupRepository

    private val adminId = 999999L

    private fun call(method: HttpMethod, url: String, token: String? = null, body: String? = null, expect: Int = 200): JsonNode {
        val res = mockMvc.request(method, url) {
            if (body != null) { contentType = MediaType.APPLICATION_JSON; content = body }
            if (token != null) header("Authorization", "Bearer $token")
        }.andExpect { status { isEqualTo(expect) } }.andReturn().response
        return objectMapper.readTree(res.getContentAsString(Charsets.UTF_8).ifEmpty { "null" })
    }

    private fun guest(name: String) = call(POST, "/api/auth/guest", body = """{"name":"$name"}""", expect = 201)["token"].asString()

    private fun upload(token: String): String {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val res = mockMvc.multipart("/api/uploads") {
            file(MockMultipartFile("images", "a.png", "image/png", png))
            header("Authorization", "Bearer $token")
        }.andReturn().response
        return Regex("/uploads/[A-Za-z0-9-]+\\.png").find(res.contentAsString)!!.value
    }

    @Test
    fun othersCannotSeeOrDelete() {
        val owner = guest("방장")
        val id = call(POST, "/api/groups", owner, """{"name":"내 방"}""", 201)["id"].asLong()
        assertFalse(call(GET, "/api/admin/me", owner)["admin"].asBoolean())
        // 자기가 방장인 방이라도 관리자 API로는 못 한다
        call(GET, "/api/admin/groups", owner, expect = 403)
        call(DELETE, "/api/admin/groups/$id", owner, expect = 403)
        call(GET, "/api/admin/me", expect = 401)
        call(GET, "/api/admin/groups", expect = 401)
        call(DELETE, "/api/admin/groups/$id", expect = 401)
        call(GET, "/api/groups/$id", owner)
    }

    @Test
    fun adminSeesAndDeletesRoomsWithoutJoining() {
        val owner = guest("방장")
        val other = guest("다른 방장")
        val shared = upload(owner)
        val own = upload(owner)
        val board = call(POST, "/api/groups", owner, """{"name":"지울 방","intro":"소개","board":true}""", 201)
        val id = board["id"].asLong()
        val meetupId = call(POST, "/api/groups/$id/meetups", owner, """{"name":"남을 소모임"}""", 201)["id"].asLong()
        val keep = call(POST, "/api/groups", other, """{"name":"남을 방"}""", 201)["id"].asLong()
        call(POST, "/api/groups/$id/posts", owner, """{"type":"POST","body":"글","imageUrls":["$shared","$own"]}""", 201)
        call(POST, "/api/groups/$keep/posts", other, """{"type":"POST","body":"글","imageUrls":["$shared"]}""", 201)

        assertTrue(adminService.isAdmin(adminId))
        val list = adminService.groups(adminId).associateBy { it.id }
        val room = list.getValue(id)
        assertEquals(listOf<Any?>("지울 방", "소개", "방장", 1L, 1L, true), listOf(room.name, room.intro, room.ownerName, room.memberCount, room.postCount, room.board))
        assertEquals("지울 방", list.getValue(meetupId).boardName)

        adminService.delete(id, adminId)
        assertFalse(groups.existsById(id))
        call(GET, "/api/groups/$id", owner, expect = 403)
        call(GET, "/api/groups/$keep", other)
        assertEquals(null, adminService.groups(adminId).first { it.id == meetupId }.boardName)
        // 그 방에만 있던 사진은 주소로도 열리지 않고, 다른 방에서도 쓰는 사진은 남는다
        call(GET, own, expect = 404)
        mockMvc.request(GET, shared).andExpect { status { isOk() } }
    }
}
