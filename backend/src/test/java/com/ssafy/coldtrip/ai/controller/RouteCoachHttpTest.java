package com.ssafy.coldtrip.ai.controller;

import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.ssafy.coldtrip.ai.tool.AlternativePlaceMapper;
import com.ssafy.coldtrip.ai.tool.SpotCandidate;
import com.ssafy.coldtrip.trip.TripMapper;
import com.ssafy.coldtrip.trip.TripSnapshot;
import com.ssafy.coldtrip.user.domain.User;
import com.ssafy.coldtrip.user.mapper.UserMapper;
import com.ssafy.coldtrip.user.security.JwtTokenService;
import jakarta.servlet.Filter;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = "coldtrip.security.jwt.secret=" + RouteCoachHttpTest.JWT_SECRET)
class RouteCoachHttpTest {
    static final String JWT_SECRET = "coldtrip-fake-jwt-key-for-automated-tests";
    private static final String URL = "/api/v1/plans/9001/ai-briefings";
    private static final String BODY = """
            {"question":"부산에서 야외 체류를 줄이고 싶어요","replaceStopIndex":1,"planVersion":0}
            """;

    @Autowired
    private WebApplicationContext application;
    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurity;
    @Autowired
    private JwtTokenService tokens;
    @MockitoBean
    private UserMapper users;
    @MockitoBean
    private AlternativePlaceMapper places;
    @MockitoBean
    private TripMapper trips;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(application).addFilters(springSecurity).build();
        when(users.isActive(1, 0)).thenReturn(true);
        when(users.isActive(2, 0)).thenReturn(true);
        when(places.findIndoorPlaces("BUSAN")).thenReturn(
                List.of(new SpotCandidate(8, "부산시립미술관", 35.1666, 129.1372)));
    }

    @Test
    void enforcesJwtOwnershipVersionAndReplacementRange() throws Exception {
        String owner = token(1);
        String other = token(2);

        mockMvc.perform(post(URL).contentType(APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHORIZED"));
        mockMvc.perform(bearer(post(URL), other).contentType(APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound());
        mockMvc.perform(bearer(post(URL), owner).contentType(APPLICATION_JSON)
                        .content(BODY.replace("\"planVersion\":0", "\"planVersion\":1")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ERR_OPTIMISTIC_LOCK_CONFLICT"));
        mockMvc.perform(bearer(post(URL), owner).contentType(APPLICATION_JSON)
                        .content(BODY.replace("\"replaceStopIndex\":1", "\"replaceStopIndex\":0")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(bearer(post(URL), owner).contentType(APPLICATION_JSON)
                        .content(BODY.replace("\"replaceStopIndex\":1", "\"replaceStopIndex\":99")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsFallbackComparisonWithoutForeignRuleSources() throws Exception {
        mockMvc.perform(bearer(post(URL), token(1)).contentType(APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FALLBACK"))
                .andExpect(jsonPath("$.data.candidates[0].placeId").value(8))
                .andExpect(jsonPath("$.data.comparison.before.verdict").isString())
                .andExpect(jsonPath("$.data.comparison.verdict").isString())
                .andExpect(jsonPath("$.data.sources.length()").value(1))
                .andExpect(jsonPath("$.data.sources[0].id").value("nhs-sps-medicine-transport"))
                .andExpect(jsonPath("$.data.sources[0].region").value("GLOBAL"))
                .andExpect(jsonPath("$.data.inputType").value("FIXTURE"))
                .andExpect(jsonPath("$.data.reason").isString());
    }

    @Test
    void briefsTheMembersSavedPlanInsteadOfTheFixture() throws Exception {
        var fixture = application.getBean(com.ssafy.coldtrip.ai.plan.FixtureTripPlanRepository.class);
        var json = new tools.jackson.databind.ObjectMapper();
        String input = json.writeValueAsString(java.util.Map.of(
                "request", fixture.findOwned(9001, 1).request(),
                "personalization", new com.ssafy.coldtrip.trip.TripDto.Personalization(
                        "tirzepatide", false, 3, "ice")));
        when(trips.find(1, 7)).thenReturn(new TripSnapshot(
                7, "내가 저장한 부산 여행", input, "{}", 4, LocalDateTime.of(2026, 12, 21, 10, 0)));

        mockMvc.perform(bearer(post("/api/v1/plans/7/ai-briefings"), token(1))
                        .contentType(APPLICATION_JSON)
                        .content(BODY.replace("\"planVersion\":0", "\"planVersion\":4")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.inputType").value("PLAN"))
                .andExpect(jsonPath("$.data.candidates[0].placeId").value(8))
                .andExpect(jsonPath("$.data.comparison.before").isMap());
        mockMvc.perform(bearer(post("/api/v1/plans/7/ai-briefings"), token(2))
                        .contentType(APPLICATION_JSON)
                        .content(BODY.replace("\"planVersion\":0", "\"planVersion\":4")))
                .andExpect(status().isNotFound());
    }

    private String token(long id) {
        var user = new User("member@example.test", "여행자", "not-used");
        ReflectionTestUtils.setField(user, "id", id);
        return tokens.issue(user).accessToken();
    }

    private static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }
}
