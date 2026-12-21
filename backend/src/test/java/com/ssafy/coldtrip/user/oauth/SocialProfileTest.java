package com.ssafy.coldtrip.user.oauth;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SocialProfileTest {

    private final JsonMapper json = new JsonMapper();

    @Test
    void usesTheProviderIdentityAndAcceptsMissingProfileName() {
        var google = SocialLoginClient.parseProfile(SocialProvider.GOOGLE, json.readTree("""
                {"sub":"google-test-id","name":"구글 회원"}
                """));
        var kakao = SocialLoginClient.parseProfile(SocialProvider.KAKAO, json.readTree("""
                {"id":1234567890123456789}
                """));
        var naver = SocialLoginClient.parseProfile(SocialProvider.NAVER, json.readTree("""
                {"resultcode":"00","response":{"id":"naver-test-id","name":"네이버 회원"}}
                """));

        assertThat(google).isEqualTo(new SocialLoginClient.SocialProfile("google-test-id", "구글 회원"));
        assertThat(kakao).isEqualTo(new SocialLoginClient.SocialProfile("1234567890123456789", "여행자"));
        assertThat(naver).isEqualTo(new SocialLoginClient.SocialProfile("naver-test-id", "네이버 회원"));
    }

    @Test
    void rejectsProviderErrorsAndMissingIdentifiers() {
        assertThatThrownBy(() -> SocialLoginClient.parseProfile(SocialProvider.NAVER, json.readTree("""
                {"resultcode":"024","response":{"id":"untrusted"}}
                """))).isInstanceOf(RestClientException.class);

        assertThatThrownBy(() -> SocialLoginClient.parseProfile(SocialProvider.GOOGLE, json.readTree("""
                {"name":"이름"}
                """))).isInstanceOf(RestClientException.class);
    }
}
