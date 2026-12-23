package com.ssafy.coldtrip.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.ssafy.coldtrip.ai.dto.BriefingDto;
import com.ssafy.coldtrip.ai.plan.FixtureTripPlanConfiguration;
import com.ssafy.coldtrip.ai.tool.AlternativePlaceMapper;
import com.ssafy.coldtrip.ai.tool.ReevaluateColdChainRouteTool;
import com.ssafy.coldtrip.ai.tool.SearchAlternativePlacesTool;
import com.ssafy.coldtrip.ai.tool.SpotCandidate;
import com.ssafy.coldtrip.external.adapter.StubExternalDataAdapter;
import com.ssafy.coldtrip.simulation.service.ColdChainTimelineService;
import com.ssafy.coldtrip.simulation.service.CustomsService;
import com.ssafy.coldtrip.simulation.service.SimulationService;
import com.ssafy.coldtrip.simulation.service.TemperatureService;
import org.junit.jupiter.api.Test;

class RouteCoachServiceTest {
    private static final long STORED_ID = 8;
    private static final SpotCandidate MUSEUM =
            new SpotCandidate(STORED_ID, "부산시립미술관", 35.1666, 129.1372);
    private static final RegulationSource CDC = new RegulationSource(
            "cdc-vaccine-storage", "CDC Vaccine Storage and Handling",
            "https://www.cdc.gov/vaccines/hcp/storage-handling/index.html",
            "2026-07-14", "보관", "US", "권장 온도와 기록을 확인한다.");

    private final AlternativePlaceMapper places = mock(AlternativePlaceMapper.class);
    private final List<RegulationSource> sources = List.of(CDC);
    private final AtomicReference<RouteCoachNarration> answer = new AtomicReference<>();
    private final AtomicReference<NarrationContext> context = new AtomicReference<>();
    private final RouteCoachNarrator narrator = input -> {
        context.set(input);
        return Optional.ofNullable(answer.get());
    };

    @Test
    void returnsOkWithRealJavaComparisonAndValidatedNarration() {
        when(places.findIndoorPlaces("BUSAN")).thenReturn(List.of(MUSEUM));
        answer.set(new RouteCoachNarration(STORED_ID, List.of(CDC.id()), "실내 장소로 바꾼 결과를 비교했어요."));

        var response = service(Duration.ofSeconds(1), sources, narrator).brief(2, 9001, request(1, 0));

        assertThat(response.status()).isEqualTo(BriefingDto.Status.OK);
        assertThat(response.candidates()).extracting(BriefingDto.Candidate::placeId).containsExactly(STORED_ID);
        assertThat(response.comparison().before()).isNotNull();
        assertThat(response.comparison().before().verdict()).isEqualTo(response.comparison().verdict());
        assertThat(response.sources()).containsExactly(CDC);
        assertThat(context.get().selected()).isEqualTo(MUSEUM);
        assertThat(response.inputType()).isEqualTo(
                com.ssafy.coldtrip.ai.plan.TripPlanSnapshot.InputType.FIXTURE);
    }

    @Test
    void keepsLongModelReasonWithoutTruncation() {
        when(places.findIndoorPlaces("BUSAN")).thenReturn(List.of(MUSEUM));
        String reason = "안".repeat(400);
        answer.set(new RouteCoachNarration(STORED_ID, List.of(CDC.id()), reason));

        var response = service(Duration.ofSeconds(1), sources, narrator).brief(2, 9001, request(1, 0));

        assertThat(response.status()).isEqualTo(BriefingDto.Status.OK);
        assertThat(response.reason()).isEqualTo(reason);
    }

    @Test
    void returnsNoCandidatesWithTheOriginalReport() {
        when(places.findIndoorPlaces("BUSAN")).thenReturn(List.of());

        var response = service(Duration.ofSeconds(1), sources, narrator).brief(2, 9001, request(1, 0));

        assertThat(response.status()).isEqualTo(BriefingDto.Status.NO_CANDIDATES);
        assertThat(response.candidates()).isEmpty();
        assertThat(response.comparison()).isNotNull();
        assertThat(response.comparison().before()).isNull();
        assertThat(response.reason()).contains("실내 후보가 없습니다");
    }

    @Test
    void rejectsOtherOwnerVersionMismatchPickupAndOutOfRangeStops() {
        when(places.findIndoorPlaces("BUSAN")).thenReturn(List.of(MUSEUM));
        var service = service(Duration.ofSeconds(1), sources, narrator);

        assertFailure(() -> service.brief(3, 9001, request(1, 0)), 404, "ERR_NOT_FOUND");
        assertFailure(() -> service.brief(2, 9001, request(1, 1)), 409, "ERR_OPTIMISTIC_LOCK_CONFLICT");
        assertThrows(IllegalArgumentException.class, () -> service.brief(2, 9001, request(0, 0)));
        assertThrows(IllegalArgumentException.class, () -> service.brief(2, 9001, request(2, 0)));
    }

    @Test
    void rejectsWrongCandidateNumericReasonAndUnprovidedSource() {
        when(places.findIndoorPlaces("BUSAN")).thenReturn(List.of(MUSEUM));
        var service = service(Duration.ofSeconds(1), sources, narrator);

        for (RouteCoachNarration invalid : List.of(
                new RouteCoachNarration(999, List.of(CDC.id()), "다른 장소를 골랐어요."),
                new RouteCoachNarration(STORED_ID, List.of(CDC.id()), "기온이 3도 내려갔어요."),
                new RouteCoachNarration(STORED_ID, List.of(CDC.id()), "Indoor alternative is safe."),
                new RouteCoachNarration(STORED_ID, List.of("unknown"), "근거 없는 출처예요."))) {
            answer.set(invalid);
            var response = service.brief(2, 9001, request(1, 0));
            assertThat(response.status()).isEqualTo(BriefingDto.Status.FALLBACK);
            assertThat(response.comparison().before()).isNotNull();
            assertThat(response.reason()).doesNotContain(invalid.reason());
        }
    }

    @Test
    void fallsBackOnModelJsonErrorEmbeddingErrorAndMissingSources() {
        when(places.findIndoorPlaces("BUSAN")).thenReturn(List.of(MUSEUM));
        RouteCoachNarrator broken = input -> {
            throw new IllegalArgumentException("invalid JSON");
        };

        var brokenResponse = service(Duration.ofSeconds(1), sources, broken)
                .brief(2, 9001, request(1, 0));
        assertThat(brokenResponse.status()).isEqualTo(BriefingDto.Status.FALLBACK);
        assertThat(brokenResponse.comparison().before()).isNotNull();

        RegulationRetriever embeddingFailure = (question, city) -> {
            throw new IllegalStateException("embedding unavailable");
        };
        var embeddingResponse = service(Duration.ofSeconds(1), embeddingFailure, narrator)
                .brief(2, 9001, request(1, 0));
        assertThat(embeddingResponse.status()).isEqualTo(BriefingDto.Status.FALLBACK);
        assertThat(embeddingResponse.sources()).isEmpty();
        assertThat(embeddingResponse.comparison().before()).isNotNull();

        var noSourceResponse = service(Duration.ofSeconds(1), (question, city) -> List.of(), narrator)
                .brief(2, 9001, request(1, 0));
        assertThat(noSourceResponse.status()).isEqualTo(BriefingDto.Status.FALLBACK);
        assertThat(noSourceResponse.sources()).isEmpty();
        assertThat(noSourceResponse.reason()).contains("확인");
    }

    @Test
    void returnsWithinTheModelTimeoutBudget() {
        when(places.findIndoorPlaces("BUSAN")).thenReturn(List.of(MUSEUM));
        answer.set(new RouteCoachNarration(STORED_ID, List.of(CDC.id()), "늦게 도착한 설명"));
        RouteCoachNarrator slow = input -> {
            long end = System.nanoTime() + Duration.ofMillis(250).toNanos();
            while (System.nanoTime() < end) {
                // A model client may ignore interruption; the response deadline must still hold.
            }
            return Optional.of(answer.get());
        };

        long started = System.nanoTime();
        var response = service(Duration.ofMillis(40), sources, slow).brief(2, 9001, request(1, 0));
        long elapsedMs = Duration.ofNanos(System.nanoTime() - started).toMillis();

        assertThat(response.status()).isEqualTo(BriefingDto.Status.FALLBACK);
        assertThat(response.comparison().before()).isNotNull();
        assertThat(elapsedMs).isLessThan(200);
    }

    @Test
    void countsCandidateSearchTimeAgainstTheTotalDeadline() {
        var search = mock(SearchAlternativePlacesTool.class);
        when(search.search(any(), eq(1))).thenAnswer(invocation -> {
            Thread.sleep(120);
            return List.of(MUSEUM);
        });
        answer.set(new RouteCoachNarration(STORED_ID, List.of(CDC.id()), "검색 뒤에 도착한 설명"));
        var external = new StubExternalDataAdapter();
        var simulator = new SimulationService(new ColdChainTimelineService(external),
                new TemperatureService(), new CustomsService(external), external);
        var plans = new FixtureTripPlanConfiguration().fixtureTripPlanRepository(9001, 2);
        var timed = new RouteCoachService(plans, search,
                new ReevaluateColdChainRouteTool(simulator), (question, city) -> sources,
                narrator, Duration.ofMillis(60));

        long started = System.nanoTime();
        var response = timed.brief(2, 9001, request(1, 0));
        long elapsedMs = Duration.ofNanos(System.nanoTime() - started).toMillis();

        assertThat(response.status()).isEqualTo(BriefingDto.Status.FALLBACK);
        assertThat(response.comparison().before()).isNotNull();
        assertThat(elapsedMs).isLessThan(200);
        assertThat(context.get()).isNull();
    }

    @Test
    void skipsTheModelWhenSlowRegulationSearchExhaustsTheDeadline() throws InterruptedException {
        when(places.findIndoorPlaces("BUSAN")).thenReturn(List.of(MUSEUM));
        var retrievalFinished = new CountDownLatch(1);
        var modelCalls = new AtomicInteger();
        RegulationRetriever slowRetrieval = (question, city) -> {
            try {
                Thread.sleep(120);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } finally {
                retrievalFinished.countDown();
            }
            return sources;
        };
        RouteCoachNarrator countingNarrator = input -> {
            modelCalls.incrementAndGet();
            return Optional.of(new RouteCoachNarration(
                    STORED_ID, List.of(CDC.id()), "늦게 시작한 모델 설명"));
        };

        long started = System.nanoTime();
        var response = service(Duration.ofMillis(40), slowRetrieval, countingNarrator)
                .brief(2, 9001, request(1, 0));
        long elapsedMs = Duration.ofNanos(System.nanoTime() - started).toMillis();

        assertThat(retrievalFinished.await(1, TimeUnit.SECONDS)).isTrue();
        Thread.sleep(30);
        assertThat(response.status()).isEqualTo(BriefingDto.Status.FALLBACK);
        assertThat(response.comparison().before()).isNotNull();
        assertThat(elapsedMs).isLessThan(200);
        assertThat(modelCalls).hasValue(0);
    }

    private RouteCoachService service(Duration timeout, List<RegulationSource> found,
            RouteCoachNarrator routeCoachNarrator) {
        return service(timeout, (question, city) -> found, routeCoachNarrator);
    }

    private RouteCoachService service(Duration timeout, RegulationRetriever retriever,
            RouteCoachNarrator routeCoachNarrator) {
        var external = new StubExternalDataAdapter();
        var simulator = new SimulationService(new ColdChainTimelineService(external),
                new TemperatureService(), new CustomsService(external), external);
        var plans = new FixtureTripPlanConfiguration().fixtureTripPlanRepository(9001, 2);
        return new RouteCoachService(plans, new SearchAlternativePlacesTool(places),
                new ReevaluateColdChainRouteTool(simulator), retriever, routeCoachNarrator, timeout);
    }

    private static BriefingDto.Request request(int stopIndex, int version) {
        return new BriefingDto.Request("부산에서 야외 체류를 줄이고 싶어요", stopIndex, version);
    }

    private static void assertFailure(org.junit.jupiter.api.function.Executable action,
            int status, String code) {
        var failure = assertThrows(RouteCoachService.Failure.class, action);
        assertThat(failure.status()).isEqualTo(status);
        assertThat(failure.code()).isEqualTo(code);
    }
}
