package com.ssafy.coldtrip.trip;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.ssafy.coldtrip.user.domain.User;
import com.ssafy.coldtrip.user.mapper.UserMapper;
import com.ssafy.coldtrip.user.security.JwtTokenService;
import jakarta.servlet.Filter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = "coldtrip.security.jwt.secret=" + TripTokenFlowTest.JWT_SECRET)
class TripTokenFlowTest {

    static final String JWT_SECRET = "coldtrip-fake-jwt-key-for-automated-tests";
    private static final String URL = "/api/v1/my-trips";
    private static final String INPUT = """
            {
              "cityCode": "TOKYO",
              "mode": "PICKUP_RETURN",
              "departureAt": "2026-12-14T10:00:00",
              "schedule": {
                "recommendedArrival": "2026-12-14T11:00:00",
                "checkInDeadline": "2026-12-14T12:00:00"
              },
              "flightAt": "2026-12-14T13:00:00",
              "flightToHomeMinutes": 60,
              "carriedMinutes": 0,
              "conditions": {
                "initialC": 5, "lowerC": 2, "upperC": 8,
                "packC": 5, "packMinutes": 240, "halfMinutes": 60
              },
              "purchases": {"totalUsd": 790, "additionalJpy": 100},
              "route": {
                "pickupIndex": 0,
                "itinerary": {
                  "start": {"latitude": 35.68, "longitude": 139.76},
                  "stops": [
                    {"location": {"latitude": 35.67, "longitude": 139.77}, "stayMinutes": 10}
                  ],
                  "airport": {"latitude": 35.55, "longitude": 139.78}
                }
              }
            }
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
    private TripMapper trips;
    @MockitoBean
    private PlatformTransactionManager transactions;

    private final Map<Long, StoredTrip> stored = new ConcurrentHashMap<>();
    private final Set<Long> memberIds = Set.of(2L, 3L);
    private final AtomicLong nextId = new AtomicLong();
    private final AtomicReference<Long> lastId = new AtomicReference<>();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(application).addFilters(springSecurity).build();
        when(transactions.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(new SimpleTransactionStatus());
        when(users.isActive(anyLong(), anyLong())).thenAnswer(invocation ->
                memberIds.contains(invocation.<Long>getArgument(0)) && invocation.<Long>getArgument(1) == 0L);
        when(trips.findMemberIdById(anyLong())).thenAnswer(invocation ->
                memberIds.contains(invocation.<Long>getArgument(0)) ? invocation.<Long>getArgument(0) : null);
        doAnswer(invocation -> {
            long owner = invocation.getArgument(0);
            long id = nextId.incrementAndGet();
            lastId.set(id);
            stored.put(id, new StoredTrip(owner, new TripSnapshot(id, invocation.getArgument(1),
                    invocation.getArgument(2), invocation.getArgument(3), 0, LocalDateTime.now())));
            return null;
        }).when(trips).insert(anyLong(), anyString(), anyString(), anyString());
        when(trips.lastId()).thenAnswer(invocation -> lastId.get());
        when(trips.find(anyLong(), anyLong())).thenAnswer(invocation -> {
            long owner = invocation.getArgument(0);
            var saved = stored.get(invocation.<Long>getArgument(1));
            return saved != null && saved.owner() == owner ? saved.snapshot() : null;
        });
        when(trips.list(anyLong())).thenAnswer(invocation -> {
            long owner = invocation.getArgument(0);
            return stored.values().stream()
                    .filter(saved -> saved.owner() == owner)
                    .map(saved -> new TripDto.Summary(saved.snapshot().id(), saved.snapshot().title(),
                            saved.snapshot().version(), saved.snapshot().createdAt()))
                    .toList();
        });
        doAnswer(invocation -> updateRename(invocation.getArgument(0), invocation.getArgument(1),
                invocation.getArgument(2), invocation.getArgument(3))).when(trips)
                .rename(anyLong(), anyLong(), anyInt(), anyString());
        doAnswer(invocation -> updateRoute(invocation.getArgument(0), invocation.getArgument(1),
                invocation.getArgument(2), invocation.getArgument(3), invocation.getArgument(4),
                invocation.getArgument(5))).when(trips)
                .update(anyLong(), anyLong(), anyInt(), anyString(), anyString(), anyString());
        doAnswer(invocation -> remove(invocation.getArgument(0), invocation.getArgument(1),
                invocation.getArgument(2))).when(trips).delete(anyLong(), anyLong(), anyInt());
    }

    @Test
    void emailAndSocialMembersUseTheirOwnJwtIdentityAcrossTheFullFilterChain() throws Exception {
        String emailToken = tokenFor(2L);
        String socialToken = tokenFor(3L);

        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mockMvc.perform(bearer(get(URL), emailToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
        mockMvc.perform(bearer(get(URL), expiredToken())).andExpect(status().isUnauthorized());

        mockMvc.perform(bearer(post(URL), emailToken).contentType(APPLICATION_JSON).content(createBody("Email")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.id").value(1));
        mockMvc.perform(bearer(post(URL), socialToken).contentType(APPLICATION_JSON).content(createBody("Social")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.id").value(2));

        assertIsolatedList(emailToken, 1);
        assertIsolatedList(socialToken, 2);
        mockMvc.perform(bearer(get(URL + "/2"), emailToken)).andExpect(status().isNotFound());
        mockMvc.perform(bearer(get(URL + "/1"), socialToken)).andExpect(status().isNotFound());

        exerciseVersionFlow(emailToken, 1);
        exerciseVersionFlow(socialToken, 2);

        assertThat(stored.get(1)).isNull();
        assertThat(stored.get(2)).isNull();
    }

    @Test
    void updatesTheOwnedRouteAndSnapshotOnlyWithTheCurrentVersion() throws Exception {
        String token = tokenFor(2L);
        mockMvc.perform(bearer(post(URL), token).contentType(APPLICATION_JSON).content(createBody("부산")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.id").value(1));
        StoredTrip original = stored.get(1L);
        String changedInput = INPUT.replace("\"stayMinutes\": 10", "\"stayMinutes\": 25");
        String update = "{\"title\":\"부산 수정\",\"version\":0,\"request\":" + changedInput + "}";

        mockMvc.perform(bearer(patch(URL + "/1"), token).contentType(APPLICATION_JSON).content(update))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.title").value("부산 수정"))
                .andExpect(jsonPath("$.data.request.route.itinerary.stops[0].stayMinutes").value(25));

        StoredTrip changed = stored.get(1L);
        assertThat(changed.snapshot().version()).isEqualTo(1);
        assertThat(changed.snapshot().inputJson()).contains("\"stayMinutes\":25");
        assertThat(changed.snapshot().resultJson()).isNotEqualTo(original.snapshot().resultJson());
        mockMvc.perform(bearer(patch(URL + "/1"), token).contentType(APPLICATION_JSON).content(update))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ERR_OPTIMISTIC_LOCK_CONFLICT"));
        assertThat(stored.get(1L)).isSameAs(changed);
        mockMvc.perform(bearer(get(URL + "/1"), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.request.route.itinerary.stops[0].stayMinutes").value(25));
    }

    @Test
    void customCoolantRoundTripsThroughTripStorageAndRecalculation() throws Exception {
        String token = tokenFor(2L);
        String request = INPUT.replace("\"packC\": 5, \"packMinutes\": 240", "\"packC\": -2.5, \"packMinutes\": 137");
        String personalization = "{\"medicine\":\"insulin\",\"opened\":false,\"quantity\":1,\"cooler\":\"custom\"}";
        String create = """
                {"title":"Custom coolant","request":%s,"personalization":%s}
                """.formatted(request, personalization);
        mockMvc.perform(bearer(post(URL), token).contentType(APPLICATION_JSON).content(create))
                .andExpect(status().isCreated());
        String savedResponse = mockMvc.perform(bearer(get(URL + "/1"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.personalization.cooler").value("custom"))
                .andExpect(jsonPath("$.data.request.conditions.packMinutes").value(137))
                .andExpect(jsonPath("$.data.request.conditions.packC").value(-2.5))
                .andExpect(jsonPath("$.data.request.conditions.halfMinutes").value(60))
                .andReturn().getResponse().getContentAsString();

        Object restored = JsonPath.read(savedResponse, "$.data.request");
        String restoredRequest = JsonPath.parse(restored).jsonString();
        String recalculation = mockMvc.perform(bearer(post("/api/v1/simulations"), token)
                        .contentType(APPLICATION_JSON).content(restoredRequest))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String preset = mockMvc.perform(bearer(post("/api/v1/simulations"), token)
                        .contentType(APPLICATION_JSON).content(INPUT))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Object savedSamples = JsonPath.read(savedResponse, "$.data.report.samples");
        assertThat(savedSamples).isEqualTo(JsonPath.read(recalculation, "$.data.samples"));
        assertThat(savedSamples).isNotEqualTo(JsonPath.read(preset, "$.data.samples"));

        String advice = "{\"plan\":" + restoredRequest + "," + personalization.substring(1);
        mockMvc.perform(bearer(post("/api/v1/reports/advice"), token).contentType(APPLICATION_JSON).content(advice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gear.summary").value(containsString("직접 설정한 냉매")));
    }

    private void assertIsolatedList(String token, long expectedId) throws Exception {
        mockMvc.perform(bearer(get(URL), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(expectedId));
    }

    private void exerciseVersionFlow(String token, long id) throws Exception {
        var original = stored.get(id).snapshot();
        assertThat(original.inputJson()).isNotBlank();
        assertThat(original.resultJson()).isNotBlank();
        mockMvc.perform(bearer(get(URL + "/" + id), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(0));
        mockMvc.perform(bearer(patch(URL + "/" + id), token).contentType(APPLICATION_JSON)
                        .content("{\"title\":\"Renamed\",\"version\":0}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.version").value(1));
        assertUnchanged(original, stored.get(id).snapshot());
        mockMvc.perform(bearer(patch(URL + "/" + id), token).contentType(APPLICATION_JSON)
                        .content("{\"title\":\"Old\",\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ERR_OPTIMISTIC_LOCK_CONFLICT"));
        mockMvc.perform(bearer(delete(URL + "/" + id + "?version=0"), token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ERR_OPTIMISTIC_LOCK_CONFLICT"));
        assertUnchanged(original, stored.get(id).snapshot());
        mockMvc.perform(bearer(delete(URL + "/" + id + "?version=1"), token))
                .andExpect(status().isNoContent());
    }

    private static void assertUnchanged(TripSnapshot original, TripSnapshot current) {
        assertThat(current.inputJson()).isEqualTo(original.inputJson());
        assertThat(current.resultJson()).isEqualTo(original.resultJson());
    }

    private int updateRename(long owner, long id, int version, String title) {
        var updated = new AtomicInteger();
        stored.computeIfPresent(id, (key, saved) -> {
            if (saved.owner() == owner && saved.snapshot().version() == version) {
                updated.set(1);
                var old = saved.snapshot();
                return new StoredTrip(owner, new TripSnapshot(id, title, old.inputJson(), old.resultJson(),
                        version + 1, old.createdAt()));
            }
            return saved;
        });
        return updated.get();
    }

    private int updateRoute(long owner, long id, int version, String title, String input, String result) {
        var updated = new AtomicInteger();
        stored.computeIfPresent(id, (key, saved) -> {
            if (saved.owner() == owner && saved.snapshot().version() == version) {
                updated.set(1);
                var old = saved.snapshot();
                return new StoredTrip(owner, new TripSnapshot(id, title, input, result,
                        version + 1, old.createdAt()));
            }
            return saved;
        });
        return updated.get();
    }

    private int remove(long owner, long id, int version) {
        var saved = stored.get(id);
        return saved != null && saved.owner() == owner && saved.snapshot().version() == version
                && stored.remove(id, saved) ? 1 : 0;
    }

    private String tokenFor(long id) {
        var user = new User("member@example.test", "여행자", "not-used");
        if (id == 3L) {
            user = User.social("google", "social-subject", "소셜 여행자");
            assertThat(user.getEmail()).isNull();
        }
        ReflectionTestUtils.setField(user, "id", id);
        return tokens.issue(user).accessToken();
    }

    private static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    private static String createBody(String title) {
        return "{\"title\":\"" + title + "\",\"request\":" + INPUT + "}";
    }

    private static String expiredToken() {
        var key = new SecretKeySpec(JWT_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("coldtrip").subject("2")
                .issuedAt(now.minusSeconds(120)).expiresAt(now.minusSeconds(90)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private record StoredTrip(long owner, TripSnapshot snapshot) {
    }
}
