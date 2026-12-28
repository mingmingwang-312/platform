package com.moim.auth

import com.moim.common.BadRequestException
import com.moim.config.MoimProperties
import org.springframework.http.MediaType
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.time.Duration

data class KakaoProfile(val id: Long, val nickname: String?, val profileImageUrl: String?)

/** 카카오가 준 사용자 토큰. 갱신 응답에는 리프레시 토큰과 scope가 빠질 수 있다. */
data class KakaoTokens(val accessToken: String, val expiresIn: Long, val refreshToken: String?, val scopes: Set<String>)

/** 카카오톡 친구. id는 우리 앱의 회원번호(User.kakaoId), uuid는 메시지를 보낼 때 쓰는 값이다. */
data class KakaoFriend(val id: Long, val uuid: String)

/** 메시지 전송 결과. sent는 카카오가 보냈다고 답한 사람 수, failures는 실패한 사람들의 오류 코드. */
data class KakaoSendResult(val sent: Int, val failures: List<Int>)

/** 카카오 API가 거절한 요청. code는 카카오 오류 코드(없으면 null). */
class KakaoApiException(val status: Int, val code: Int?, message: String) : RuntimeException(message)

/** 카카오 API: 로그인(인가 코드 → 토큰 → 사용자 정보), 친구 목록, 친구에게 카카오톡 메시지. */
@Component
class KakaoClient(private val properties: MoimProperties, private val objectMapper: ObjectMapper) {

    private val rest = RestClient.builder()
        .requestFactory(JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()).apply { setReadTimeout(Duration.ofSeconds(15)) })
        .build()

    /** [scope]를 주면 그 항목의 동의를 추가로 받는 주소가 된다. */
    fun authorizeUrl(redirectUri: String, scope: String? = null): String =
        "${properties.kakao.authUrl}/oauth/authorize?response_type=code" +
            "&client_id=${properties.kakao.restApiKey}" +
            "&redirect_uri=${URLEncoder.encode(redirectUri, Charsets.UTF_8)}" +
            (scope?.let { "&scope=${URLEncoder.encode(it, Charsets.UTF_8)}" } ?: "")

    fun fetchProfile(code: String, redirectUri: String): KakaoProfile = login { profile(exchange(code, redirectUri).accessToken) }

    /** 인가 코드로 토큰과 사용자 정보를 함께 받는다. 토큰을 보관해야 할 때 쓴다. */
    fun authorize(code: String, redirectUri: String): Pair<KakaoTokens, KakaoProfile> =
        login { exchange(code, redirectUri).let { it to profile(it.accessToken) } }

    /** 카카오에서 이 앱과의 연결을 끊는다. 동의 내역과 발급한 토큰이 모두 사라진다. */
    fun unlink(accessToken: String) {
        post("${properties.kakao.apiUrl}/v1/user/unlink", emptyMap(), accessToken)
    }

    private fun <T> login(block: () -> T): T {
        if (!properties.kakao.enabled) throw BadRequestException("카카오 로그인을 사용할 수 없어요.")
        try {
            return block()
        } catch (e: KakaoApiException) {
            throw BadRequestException("카카오 로그인에 실패했어요. 다시 시도해 주세요.")
        }
    }

    private fun exchange(code: String, redirectUri: String): KakaoTokens =
        token(mapOf("grant_type" to "authorization_code", "redirect_uri" to redirectUri, "code" to code))

    fun refresh(refreshToken: String): KakaoTokens =
        token(mapOf("grant_type" to "refresh_token", "refresh_token" to refreshToken))

    private fun token(params: Map<String, String>): KakaoTokens {
        val secret = properties.kakao.clientSecret
        val all = params + ("client_id" to properties.kakao.restApiKey) +
            (if (secret.isNotBlank()) mapOf("client_secret" to secret) else emptyMap())
        val res = post("${properties.kakao.authUrl}/oauth/token", all)
        return KakaoTokens(
            accessToken = res.text("access_token") ?: throw KakaoApiException(200, null, "access_token 없음"),
            expiresIn = res.path("expires_in").asLong(0),
            refreshToken = res.text("refresh_token"),
            scopes = res.text("scope")?.split(' ', ',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
        )
    }

    private fun profile(accessToken: String): KakaoProfile {
        val me = get("${properties.kakao.apiUrl}/v2/user/me", accessToken)
        val profile = me.path("kakao_account").path("profile")
        return KakaoProfile(me.path("id").asLong(), profile.text("nickname"), profile.text("profile_image_url"))
    }

    /** 이 앱에 로그인하고 친구 목록 제공에 동의한 카카오톡 친구들. */
    fun friends(accessToken: String): List<KakaoFriend> {
        val found = mutableListOf<KakaoFriend>()
        for (page in 0 until MAX_FRIEND_PAGES) {
            val res = get("${properties.kakao.apiUrl}/v1/api/talk/friends?limit=$FRIEND_PAGE&offset=${page * FRIEND_PAGE}", accessToken)
            val elements = res.path("elements").toList()
            elements.forEach { e -> e.text("uuid")?.let { found += KakaoFriend(e.path("id").asLong(), it) } }
            if (elements.size < FRIEND_PAGE) break
        }
        return found
    }

    /** 친구에게 텍스트 메시지를 보낸다. 한 번에 [MAX_RECEIVERS]명까지. */
    fun sendText(accessToken: String, uuids: List<String>, text: String, url: String): KakaoSendResult {
        val link = mapOf("web_url" to url, "mobile_web_url" to url)
        val template = mapOf("object_type" to "text", "text" to text, "link" to link, "button_title" to "열어 보기")
        val res = post(
            "${properties.kakao.apiUrl}/v1/api/talk/friends/message/default/send",
            mapOf("receiver_uuids" to objectMapper.writeValueAsString(uuids), "template_object" to objectMapper.writeValueAsString(template)),
            accessToken,
        )
        return KakaoSendResult(
            sent = res.path("successful_receiver_uuids").toList().size,
            failures = res.path("failure_info").toList().map { it.path("code").asInt(0) },
        )
    }

    private fun get(url: String, accessToken: String): JsonNode = call {
        rest.get().uri(URI(url)).header("Authorization", "Bearer $accessToken").retrieve().body(JsonNode::class.java)
    }

    private fun post(url: String, params: Map<String, String>, accessToken: String? = null): JsonNode = call {
        val form = LinkedMultiValueMap<String, String>().apply { params.forEach { (k, v) -> add(k, v) } }
        rest.post().uri(URI(url))
            .headers { h -> accessToken?.let(h::setBearerAuth) }
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form).retrieve().body(JsonNode::class.java)
    }

    private fun call(block: () -> JsonNode?): JsonNode = try {
        block() ?: throw KakaoApiException(200, null, "빈 응답")
    } catch (e: RestClientResponseException) {
        val code = runCatching { objectMapper.readTree(e.responseBodyAsString).get("code")?.asInt() }.getOrNull()
        throw KakaoApiException(e.statusCode.value(), code, e.responseBodyAsString.take(300))
    } catch (e: RestClientException) {
        throw KakaoApiException(0, null, e.message ?: "연결 실패")
    }

    private fun JsonNode.text(name: String): String? = path(name).asString(null)?.takeIf { it.isNotBlank() }

    companion object {
        const val MAX_RECEIVERS = 5
        private const val FRIEND_PAGE = 100
        private const val MAX_FRIEND_PAGES = 20
    }
}
