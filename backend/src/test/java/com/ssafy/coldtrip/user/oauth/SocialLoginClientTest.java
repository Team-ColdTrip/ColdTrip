package com.ssafy.coldtrip.user.oauth;

import java.net.URI;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SocialLoginClientTest {

    private static final String ORIGIN = "http://localhost:5173";
    private static final String CODE = "test+code&value";
    private static final String STATE = "test-state";
    // RFC 7636 Appendix B verifier and its published S256 challenge.
    private static final String VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";
    private static final String GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";

    private final MockRestServiceServer server;
    private final SocialLoginClient client;

    SocialLoginClientTest() {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new SocialLoginClient(new SocialLoginProperties(URI.create(ORIGIN),
                new SocialLoginProperties.Credentials("test-google", "test-google-secret"),
                new SocialLoginProperties.Credentials("test-kakao", ""),
                new SocialLoginProperties.Credentials("test-naver", "test-naver-secret")),
                builder.build());
    }

    @AfterEach
    void verifyHttpRequests() {
        server.verify();
    }

    @Test
    void googleAuthorizationUsesS256AndTheRegisteredCallback() {
        URI authorization = client.authorizationUri(SocialProvider.GOOGLE, STATE, VERIFIER);

        assertThat(authorization.getHost()).isEqualTo("accounts.google.com");
        assertThat(authorization.getPath()).isEqualTo("/o/oauth2/v2/auth");
        assertThat(authorization.getRawQuery()).contains(
                "response_type=code",
                "client_id=test-google",
                "state=test-state",
                "scope=openid%20profile",
                "redirect_uri=http%3A%2F%2Flocalhost%3A5173%2Fapi%2Fauth%2Fsocial%2Fgoogle%2Fcallback",
                "code_challenge_method=S256",
                "code_challenge=E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        ).doesNotContain("code_verifier", "client_secret");
    }

    @Test
    void googleExchangesCodeAndVerifierAndFetchesUserInfo() {
        var form = googleTokenForm();
        expectTokenExchange(GOOGLE_TOKEN_URL, form);
        expectProfile("https://openidconnect.googleapis.com/v1/userinfo", """
                {"sub":"google-sub","name":"구글 여행자"}
                """);

        assertThat(client.login(SocialProvider.GOOGLE, CODE, STATE, VERIFIER))
                .isEqualTo(new SocialLoginClient.SocialProfile("google-sub", "구글 여행자"));
    }

    @Test
    void kakaoWithNoClientSecretSendsCodeAndReadsNumericId() {
        var form = tokenForm("kakao");
        form.add("redirect_uri", ORIGIN + "/api/auth/social/kakao/callback");
        expectTokenExchange("https://kauth.kakao.com/oauth/token", form);
        expectProfile("https://kapi.kakao.com/v2/user/me", """
                {"id":1234567890123456789,"kakao_account":{"profile":{"nickname":"카카오 여행자"}}}
                """);

        assertThat(client.login(SocialProvider.KAKAO, CODE, STATE, null))
                .isEqualTo(new SocialLoginClient.SocialProfile("1234567890123456789", "카카오 여행자"));
    }

    @Test
    void naverSendsStateAndReadsTheNestedProfile() {
        var form = tokenForm("naver");
        form.add("client_secret", "test-naver-secret");
        form.add("state", STATE);
        expectTokenExchange("https://nid.naver.com/oauth2.0/token", form);
        expectProfile("https://openapi.naver.com/v1/nid/me", """
                {"resultcode":"00","response":{"id":"naver-sub","name":"네이버 여행자"}}
                """);

        assertThat(client.login(SocialProvider.NAVER, CODE, STATE, null))
                .isEqualTo(new SocialLoginClient.SocialProfile("naver-sub", "네이버 여행자"));
    }

    @Test
    void stopsBeforeProfileRequestWhenTokenEndpointRejectsCode() {
        server.expect(requestTo(GOOGLE_TOKEN_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formData(googleTokenForm()))
                .andRespond(withBadRequest().contentType(MediaType.APPLICATION_JSON).body("""
                        {"error":"invalid_grant"}
                        """));

        assertThatThrownBy(() -> client.login(SocialProvider.GOOGLE, CODE, STATE, VERIFIER))
                .isInstanceOf(RestClientException.class);
    }

    @Test
    void stopsBeforeProfileRequestWhenAccessTokenIsMissing() {
        server.expect(requestTo(GOOGLE_TOKEN_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formData(googleTokenForm()))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.login(SocialProvider.GOOGLE, CODE, STATE, VERIFIER))
                .isInstanceOf(RestClientException.class)
                .hasMessageContaining("did not return an access token");
    }

    private static MultiValueMap<String, String> googleTokenForm() {
        var form = tokenForm("google");
        form.add("client_secret", "test-google-secret");
        form.add("redirect_uri", ORIGIN + "/api/auth/social/google/callback");
        form.add("code_verifier", VERIFIER);
        return form;
    }

    private static MultiValueMap<String, String> tokenForm(String provider) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", "test-" + provider);
        form.add("code", CODE);
        return form;
    }

    private void expectTokenExchange(String url, MultiValueMap<String, String> form) {
        server.expect(requestTo(url))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().formData(form))
                .andRespond(withSuccess("""
                        {"access_token":"fixture-access-token","token_type":"Bearer"}
                        """, MediaType.APPLICATION_JSON));
    }

    private void expectProfile(String url, String body) {
        server.expect(requestTo(url))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer fixture-access-token"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }
}
