package com.ssafy.coldtrip.user;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.ssafy.coldtrip.user.domain.User;
import com.ssafy.coldtrip.user.mapper.UserMapper;
import com.ssafy.coldtrip.user.oauth.SocialLoginClient;
import com.ssafy.coldtrip.user.oauth.SocialProvider;
import jakarta.servlet.Filter;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "coldtrip.security.jwt.secret=" + AccountFlowTest.JWT_SECRET)
class AccountFlowTest {

    static final String JWT_SECRET = "coldtrip-fake-jwt-key-for-automated-tests";
    private static final String AUTH = "/api/auth";
    private static final long USER_ID = 7L;
    private static final String EMAIL = "traveler@example.test";
    private static final String PASSWORD = "coldtrip-test-password";

    @Autowired
    private WebApplicationContext application;
    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurity;
    @Autowired
    private ObjectMapper json;
    @MockitoBean
    private UserMapper mapper;
    @MockitoSpyBean
    private SocialLoginClient socialClient;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(application).addFilters(springSecurity).build();
    }

    @Test
    void emailSignupLoginUpdateLogoutAndWithdrawal() throws Exception {
        var stored = new AtomicReference<User>();
        doAnswer(invocation -> {
            User account = invocation.getArgument(0);
            ReflectionTestUtils.setField(account, "id", USER_ID);
            stored.set(account);
            return null;
        }).when(mapper).insert(any(User.class));
        when(mapper.findById(USER_ID)).thenAnswer(invocation -> stored.get());
        when(mapper.isActive(USER_ID, 0L)).thenAnswer(invocation -> stored.get() != null);
        when(mapper.findByEmail(EMAIL)).thenAnswer(invocation -> stored.get());
        doAnswer(invocation -> {
            ReflectionTestUtils.setField(stored.get(), "name", invocation.<String>getArgument(1));
            return null;
        }).when(mapper).updateName(eq(USER_ID), anyString());
        when(mapper.deleteById(USER_ID)).thenAnswer(invocation -> stored.getAndSet(null) == null ? 0 : 1);

        var registration = mockMvc.perform(post(AUTH + "/signup").contentType(APPLICATION_JSON)
                        .content("""
                                {"name":"여행자","email":"Traveler@example.test","password":"%s"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(USER_ID))
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.accessToken").doesNotExist()).andReturn();
        assertThat(session(registration)).isNull();
        assertThat(stored.get().getPasswordHash()).isNotEqualTo(PASSWORD);

        mockMvc.perform(get(AUTH + "/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHORIZED"));
        mockMvc.perform(login("incorrect")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHORIZED"));
        var login = mockMvc.perform(login(PASSWORD)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expiresAt").isString()).andReturn();
        assertThat(session(login)).isNull();
        String token = accessToken(login);

        mockMvc.perform(bearer(get(AUTH + "/me"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("여행자"))
                .andExpect(jsonPath("$.data.provider").doesNotExist());

        String name50 = "가".repeat(50);
        mockMvc.perform(bearer(patch(AUTH + "/me"), token)
                        .contentType(APPLICATION_JSON).content(json.writeValueAsString(Map.of("name", name50))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value(name50));
        mockMvc.perform(bearer(patch(AUTH + "/me"), token)
                        .contentType(APPLICATION_JSON).content(json.writeValueAsString(Map.of("name", name50 + "가"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ERR_VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"));

        mockMvc.perform(post(AUTH + "/logout")).andExpect(status().isUnauthorized());
        mockMvc.perform(bearer(post(AUTH + "/logout"), token)).andExpect(status().isNoContent());
        mockMvc.perform(bearer(delete(AUTH + "/me"), token)).andExpect(status().isNoContent());
        assertThat(stored.get()).isNull();
        mockMvc.perform(bearer(get(AUTH + "/me"), token)).andExpect(status().isUnauthorized());
    }

    @Test
    void signupRejectsUnicodeSpacesAndOversizedUtf8Passwords() throws Exception {
        assertInvalidSignup("\u00a0\u202f", PASSWORD, "name");
        assertInvalidSignup("회원", "한".repeat(25), "password");
        verifyNoInteractions(mapper);
    }

    private void assertInvalidSignup(String name, String password, String field) throws Exception {
        var body = Map.of("name", name, "email", EMAIL, "password", password);
        mockMvc.perform(post(AUTH + "/signup").contentType(APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field));
    }

    @Test
    void passwordChangeChecksOwnerAndRevokesPreviousToken() throws Exception {
        var user = new User(EMAIL, "여행자", passwordEncoder.encode(PASSWORD));
        ReflectionTestUtils.setField(user, "id", USER_ID);
        when(mapper.findByEmail(EMAIL)).thenReturn(user);
        when(mapper.findById(USER_ID)).thenReturn(user);
        when(mapper.isActive(USER_ID, 0L)).thenReturn(true);
        var token = accessToken(mockMvc.perform(login(PASSWORD)).andExpect(status().isOk()).andReturn());
        var replacement = PASSWORD + "-new";
        mockMvc.perform(changePassword(PASSWORD, replacement)).andExpect(status().isUnauthorized());
        mockMvc.perform(bearer(changePassword("wrong", replacement), token)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("currentPassword"));
        for (var invalid : List.of("short", PASSWORD, "한".repeat(25))) {
            mockMvc.perform(bearer(changePassword(PASSWORD, invalid), token)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("newPassword"));
        }
        verify(mapper, org.mockito.Mockito.never()).changePassword(eq(USER_ID), eq(0L), anyString());
        when(mapper.changePassword(eq(USER_ID), eq(0L), anyString())).thenAnswer(invocation -> {
            String hash = invocation.getArgument(2);
            assertThat(passwordEncoder.matches(replacement, hash)).isTrue();
            ReflectionTestUtils.setField(user, "passwordHash", hash);
            ReflectionTestUtils.setField(user, "authVersion", 1L);
            return 1;
        });
        mockMvc.perform(bearer(changePassword(PASSWORD, replacement), token)).andExpect(status().isNoContent());
        when(mapper.isActive(USER_ID, 0L)).thenReturn(false);
        when(mapper.isActive(USER_ID, 1L)).thenReturn(true);
        mockMvc.perform(bearer(get(AUTH + "/me"), token)).andExpect(status().isUnauthorized());
        mockMvc.perform(login(PASSWORD)).andExpect(status().isUnauthorized());
        var fresh = accessToken(mockMvc.perform(login(replacement)).andExpect(status().isOk()).andReturn());
        mockMvc.perform(bearer(get(AUTH + "/me"), fresh)).andExpect(status().isOk());
    }

    @Test
    void socialAccountCannotSetLocalPassword() throws Exception {
        when(mapper.isActive(USER_ID, 0L)).thenReturn(true);
        when(mapper.findById(USER_ID)).thenReturn(User.social("kakao", "123", "여행자"));
        String token = signedToken(Instant.now().minusSeconds(5), Instant.now().plusSeconds(60));
        mockMvc.perform(bearer(changePassword(PASSWORD, PASSWORD + "-new"), token))
                .andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder changePassword(String current, String replacement) throws Exception {
        return patch(AUTH + "/me/password").contentType(APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("currentPassword", current, "newPassword", replacement)));
    }

    @Test
    void duplicateEmailReturnsTheNotionErrorContract() throws Exception {
        doThrow(new DuplicateKeyException("fixture")).when(mapper).insert(any(User.class));
        mockMvc.perform(post(AUTH + "/signup").contentType(APPLICATION_JSON)
                        .content("""
                                {"name":"여행자","email":"traveler@example.test","password":"%s"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ERR_EMAIL_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("email"));
    }

    @Test
    void invalidSignatureExpiredTokenAndStaleWithdrawalAreRejected() throws Exception {
        Instant now = Instant.now();
        String expired = signedToken(now.minusSeconds(120), now.minusSeconds(90));
        String stale = signedToken(now.minusSeconds(360), now.plusSeconds(600));
        int signatureStart = stale.lastIndexOf('.') + 1;
        char other = stale.charAt(signatureStart) == 'A' ? 'B' : 'A';
        String tampered = stale.substring(0, signatureStart) + other + stale.substring(signatureStart + 1);

        mockMvc.perform(bearer(get(AUTH + "/me"), expired)).andExpect(status().isUnauthorized());
        mockMvc.perform(bearer(get(AUTH + "/me"), tampered)).andExpect(status().isUnauthorized());
        verifyNoInteractions(mapper);

        when(mapper.isActive(USER_ID, 0L)).thenReturn(true);
        mockMvc.perform(bearer(delete(AUTH + "/me"), stale)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("본인 확인이 만료되었습니다."));
    }

    @Test
    void onlyExplicitDenialIsReportedAsCancellation() throws Exception {
        var state = mockGoogleAuthorization();
        String path = AUTH + "/social/google";
        for (String error : List.of("access_denied", "server_error", "")) {
            var browser = csrf(null);
            mockMvc.perform(browser.apply(post(path + "/start"))).andExpect(status().isOk());
            var callback = get(path + "/callback").session(browser.session()).param("state", state.get());
            if (!error.isEmpty()) {
                callback.param("error", error);
            }
            String outcome = error.equals("access_denied") ? "cancelled" : "failed";
            mockMvc.perform(callback).andExpect(status().isSeeOther())
                    .andExpect(header().string("Location", "/login?social=" + outcome));
        }
        verifyNoInteractions(mapper);
    }

    @Test
    void socialCallbackAndTokenExchangeAreBoundToTheSessionAndSingleUse() throws Exception {
        var capturedState = mockGoogleAuthorization();
        var guest = csrf(null);
        String socialPath = AUTH + "/social/google";
        mockMvc.perform(post(socialPath + "/start")).andExpect(status().isForbidden());
        mockMvc.perform(guest.apply(post(socialPath + "/start"))).andExpect(status().isOk());
        mockMvc.perform(get(socialPath + "/callback").param("state", capturedState.get()).param("code", "sample"))
                .andExpect(status().isSeeOther()).andExpect(header().string("Location", "/login?social=expired"));
        mockMvc.perform(get(socialPath + "/callback").session(guest.session()).param("state", "wrong").param("code", "sample"))
                .andExpect(status().isSeeOther()).andExpect(header().string("Location", "/login?social=expired"));
        verifyNoInteractions(mapper);

        var account = User.social("google", "google-user", "소셜 여행자");
        ReflectionTestUtils.setField(account, "id", USER_ID);
        doReturn(new SocialLoginClient.SocialProfile("google-user", "소셜 여행자"))
                .when(socialClient).login(eq(SocialProvider.GOOGLE), eq("sample"), eq(capturedState.get()), anyString());
        when(mapper.findBySocialIdentity("google", "google-user")).thenReturn(account);
        when(mapper.findById(USER_ID)).thenReturn(account);
        when(mapper.isActive(USER_ID, 0L)).thenReturn(true);

        var callback = mockMvc.perform(get(socialPath + "/callback").session(guest.session())
                        .param("state", capturedState.get()).param("code", "sample"))
                .andExpect(status().isSeeOther()).andReturn();
        String location = callback.getResponse().getHeader("Location");
        assertThat(location).startsWith("/login#socialCode=");
        String exchangeCode = location.substring("/login#socialCode=".length());
        assertThat(exchangeCode).matches("[a-zA-Z0-9_-]{43}");
        var browser = csrf(session(callback));
        mockMvc.perform(get(AUTH + "/me").session(browser.session())).andExpect(status().isUnauthorized());
        mockMvc.perform(post(AUTH + "/social/exchange").session(browser.session()).contentType(APPLICATION_JSON)
                        .content(exchangeBody(exchangeCode))).andExpect(status().isForbidden());
        mockMvc.perform(csrf(null).apply(post(AUTH + "/social/exchange")).contentType(APPLICATION_JSON)
                        .content(exchangeBody(exchangeCode))).andExpect(status().isUnauthorized());

        var exchange = mockMvc.perform(browser.apply(post(AUTH + "/social/exchange")).contentType(APPLICATION_JSON)
                        .content(exchangeBody(exchangeCode)))
                .andExpect(status().isOk()).andReturn();
        mockMvc.perform(bearer(get(AUTH + "/me"), accessToken(exchange)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("소셜 여행자"));
        mockMvc.perform(browser.apply(post(AUTH + "/social/exchange")).contentType(APPLICATION_JSON)
                        .content(exchangeBody(exchangeCode))).andExpect(status().isUnauthorized());
        mockMvc.perform(get(socialPath + "/callback").session(browser.session())
                        .param("state", capturedState.get()).param("code", "sample"))
                .andExpect(status().isSeeOther()).andExpect(header().string("Location", "/login?social=expired"));
        verify(socialClient).login(eq(SocialProvider.GOOGLE), eq("sample"), eq(capturedState.get()), anyString());
    }

    @Test
    void socialLoginKeepsRequestsFromTwoTabs() throws Exception {
        var states = new ArrayList<String>();
        doReturn(true).when(socialClient).enabled(SocialProvider.GOOGLE);
        doAnswer(invocation -> {
            states.add(invocation.getArgument(1));
            return URI.create("https://accounts.google.com/o/oauth2/v2/auth");
        }).when(socialClient).authorizationUri(eq(SocialProvider.GOOGLE), anyString(), anyString());
        var account = User.social("google", "google-user", "소셜 여행자");
        ReflectionTestUtils.setField(account, "id", USER_ID);
        doReturn(new SocialLoginClient.SocialProfile("google-user", "소셜 여행자"))
                .when(socialClient).login(eq(SocialProvider.GOOGLE), anyString(), anyString(), anyString());
        when(mapper.findBySocialIdentity("google", "google-user")).thenReturn(account);
        when(mapper.findById(USER_ID)).thenReturn(account);
        when(mapper.isActive(USER_ID, 0L)).thenReturn(true);
        var browser = csrf(null);
        String socialPath = AUTH + "/social/google";
        mockMvc.perform(browser.apply(post(socialPath + "/start"))).andExpect(status().isOk());
        mockMvc.perform(browser.apply(post(socialPath + "/start"))).andExpect(status().isOk());

        for (int index = 0; index < states.size(); index++) {
            mockMvc.perform(get(socialPath + "/callback").session(browser.session())
                            .param("state", states.get(index)).param("code", "sample-" + index))
                    .andExpect(status().isSeeOther())
                    .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/login#socialCode=")));
        }
    }
    private AtomicReference<String> mockGoogleAuthorization() {
        var capturedState = new AtomicReference<String>();
        doReturn(true).when(socialClient).enabled(SocialProvider.GOOGLE);
        doAnswer(invocation -> {
            capturedState.set(invocation.getArgument(1));
            return URI.create("https://accounts.google.com/o/oauth2/v2/auth");
        }).when(socialClient).authorizationUri(eq(SocialProvider.GOOGLE), anyString(), anyString());
        return capturedState;
    }

    private String accessToken(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsString()).path("data").path("accessToken").asString();
    }

    private static MockHttpServletRequestBuilder login(String password) {
        return post(AUTH + "/login").contentType(APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(EMAIL, password));
    }

    private static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    private static String signedToken(Instant issuedAt, Instant expiresAt) {
        var key = new SecretKeySpec(JWT_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        var claims = JwtClaimsSet.builder().issuer("coldtrip").subject(Long.toString(USER_ID))
                .issuedAt(issuedAt).expiresAt(expiresAt).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private static String exchangeBody(String code) {
        return """
                {"code":"%s"}
                """.formatted(code);
    }

    private Csrf csrf(MockHttpSession existing) throws Exception {
        var request = get("/api/auth/csrf");
        if (existing != null) {
            request.session(existing);
        }
        var result = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
        var data = json.readTree(result.getResponse().getContentAsString()).path("data");
        return new Csrf(session(result), data.path("headerName").asString(), data.path("token").asString());
    }

    private static MockHttpSession session(MvcResult result) {
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private record Csrf(MockHttpSession session, String header, String token) {
        MockHttpServletRequestBuilder apply(MockHttpServletRequestBuilder request) {
            return request.session(session).header(header, token);
        }
    }
}
