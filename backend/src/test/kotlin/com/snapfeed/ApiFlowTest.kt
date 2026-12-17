package com.snapfeed

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.multipart
import org.springframework.test.web.servlet.post
import tools.jackson.databind.ObjectMapper

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiFlowTest {

    @Autowired lateinit var mockMvc: MockMvc
    @Autowired lateinit var objectMapper: ObjectMapper

    // 1x1 PNG
    private val png = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 0x49, 0x48, 0x44, 0x52,
    )

    private fun signup(username: String): String {
        val body = """{"username":"$username","password":"password123","displayName":"$username"}"""
        val result = mockMvc.post("/api/auth/signup") {
            contentType = MediaType.APPLICATION_JSON
            content = body
        }.andExpect { status { isCreated() } }.andReturn()
        return objectMapper.readTree(result.response.contentAsString)["token"].asString()
    }

    @Test
    fun fullPostFlow() {
        val alice = signup("alice")
        val bob = signup("bob")

        // 로그인 없이 글쓰기는 401
        mockMvc.multipart("/api/posts") { param("content", "hi") }
            .andExpect { status { isUnauthorized() } }

        // 이미지가 아닌 파일은 400
        mockMvc.multipart("/api/posts") {
            file(MockMultipartFile("images", "a.txt", "text/plain", "hello".toByteArray()))
            header("Authorization", "Bearer $alice")
        }.andExpect { status { isBadRequest() } }

        val created = mockMvc.multipart("/api/posts") {
            param("content", "첫 게시글")
            file(MockMultipartFile("images", "a.png", "image/png", png))
            header("Authorization", "Bearer $alice")
        }.andExpect {
            status { isCreated() }
            jsonPath("$.author.username") { value("alice") }
            jsonPath("$.imageUrls[0]") { exists() }
        }.andReturn()
        val postId = objectMapper.readTree(created.response.contentAsString)["id"].asLong()

        mockMvc.post("/api/posts/$postId/like") { header("Authorization", "Bearer $bob") }
            .andExpect { jsonPath("$.likeCount") { value(1) } }

        mockMvc.post("/api/posts/$postId/comments") {
            header("Authorization", "Bearer $bob")
            contentType = MediaType.APPLICATION_JSON
            content = """{"content":"멋져요"}"""
        }.andExpect { status { isCreated() } }

        mockMvc.get("/api/posts") { header("Authorization", "Bearer $bob") }.andExpect {
            jsonPath("$.posts[0].likeCount") { value(1) }
            jsonPath("$.posts[0].commentCount") { value(1) }
            jsonPath("$.posts[0].likedByMe") { value(true) }
        }

        // 팔로우 전에는 팔로잉 피드가 비어 있다
        mockMvc.get("/api/posts?scope=following") { header("Authorization", "Bearer $bob") }
            .andExpect { jsonPath("$.posts.length()") { value(0) } }
        mockMvc.post("/api/users/alice/follow") { header("Authorization", "Bearer $bob") }
            .andExpect { jsonPath("$.followerCount") { value(1) } }
        mockMvc.get("/api/posts?scope=following") { header("Authorization", "Bearer $bob") }
            .andExpect { jsonPath("$.posts.length()") { value(1) } }

        mockMvc.get("/api/users/alice") { header("Authorization", "Bearer $bob") }.andExpect {
            jsonPath("$.postCount") { value(1) }
            jsonPath("$.followedByMe") { value(true) }
        }

        // 다른 사람 글은 삭제할 수 없다
        mockMvc.delete("/api/posts/$postId") { header("Authorization", "Bearer $bob") }
            .andExpect { status { isForbidden() } }
        mockMvc.delete("/api/posts/$postId") { header("Authorization", "Bearer $alice") }
            .andExpect { status { isNoContent() } }
        mockMvc.get("/api/posts/$postId").andExpect { status { isNotFound() } }
    }

    @Test
    fun loginFailsWithWrongPassword() {
        signup("carol")
        mockMvc.post("/api/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"username":"carol","password":"wrong-password"}"""
        }.andExpect { status { isUnauthorized() } }
    }
}
