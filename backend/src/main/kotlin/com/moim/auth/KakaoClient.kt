package com.moim.auth

import com.moim.common.BadRequestException
import com.moim.config.MoimProperties
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import tools.jackson.databind.JsonNode

data class KakaoProfile(val id: Long, val nickname: String?, val profileImageUrl: String?)

/** 카카오 로그인: 인가 코드 → 액세스 토큰 → 사용자 정보(닉네임, 프로필 사진). */
@Component
class KakaoClient(private val properties: MoimProperties) {

    private val rest = RestClient.create()

    fun authorizeUrl(redirectUri: String): String =
        "https://kauth.kakao.com/oauth/authorize?response_type=code" +
            "&client_id=${properties.kakao.restApiKey}" +
            "&redirect_uri=${java.net.URLEncoder.encode(redirectUri, Charsets.UTF_8)}"

    fun fetchProfile(code: String, redirectUri: String): KakaoProfile {
        if (!properties.kakao.enabled) throw BadRequestException("카카오 로그인을 사용할 수 없어요.")
        try {
            val form = LinkedMultiValueMap<String, String>().apply {
                add("grant_type", "authorization_code")
                add("client_id", properties.kakao.restApiKey)
                add("redirect_uri", redirectUri)
                add("code", code)
                if (properties.kakao.clientSecret.isNotBlank()) add("client_secret", properties.kakao.clientSecret)
            }
            val token = rest.post().uri("https://kauth.kakao.com/oauth/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(JsonNode::class.java)
                ?.get("access_token")?.asString()
                ?: throw BadRequestException("카카오 로그인에 실패했어요.")
            val me = rest.get().uri("https://kapi.kakao.com/v2/user/me")
                .header("Authorization", "Bearer $token")
                .retrieve()
                .body(JsonNode::class.java)
                ?: throw BadRequestException("카카오 로그인에 실패했어요.")
            val profile = me.path("kakao_account").path("profile")
            return KakaoProfile(
                id = me.path("id").asLong(),
                nickname = profile.path("nickname").asString(null)?.takeIf { it.isNotBlank() },
                profileImageUrl = profile.path("profile_image_url").asString(null)?.takeIf { it.isNotBlank() },
            )
        } catch (e: RestClientException) {
            throw BadRequestException("카카오 로그인에 실패했어요. 다시 시도해 주세요.")
        }
    }
}
