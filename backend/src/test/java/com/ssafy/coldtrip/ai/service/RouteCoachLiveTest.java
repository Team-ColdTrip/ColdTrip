package com.ssafy.coldtrip.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.ssafy.coldtrip.ai.plan.FixtureTripPlanConfiguration;
import com.ssafy.coldtrip.ai.tool.ReevaluateColdChainRouteTool;
import com.ssafy.coldtrip.ai.tool.SpotCandidate;
import com.ssafy.coldtrip.external.adapter.StubExternalDataAdapter;
import com.ssafy.coldtrip.simulation.service.ColdChainTimelineService;
import com.ssafy.coldtrip.simulation.service.CustomsService;
import com.ssafy.coldtrip.simulation.service.SimulationService;
import com.ssafy.coldtrip.simulation.service.TemperatureService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("ai-live")
@EnabledIfEnvironmentVariable(named = "COLDTRIP_LIVE_AI_CHECK", matches = "true")
@SpringBootTest(properties = "coldtrip.security.jwt.secret=live-check-placeholder-secret-32-bytes")
class RouteCoachLiveTest {

    @Autowired
    private RegulationRetriever regulations;
    @Autowired
    private RouteCoachNarrator narrator;

    @Test
    void survivesEmbeddingFailureAndAcceptsOneValidatedModelExplanation() {
        var external = new StubExternalDataAdapter();
        var simulator = new SimulationService(new ColdChainTimelineService(external),
                new TemperatureService(), new CustomsService(external), external);
        var plan = new FixtureTripPlanConfiguration()
                .fixtureTripPlanRepository(9001, 1).findOwned(9001, 1);
        var candidate = new SpotCandidate(8, "부산시립미술관", 35.1666, 129.1372);
        var comparison = new ReevaluateColdChainRouteTool(simulator)
                .reevaluate(plan, 1, List.of(candidate), candidate.placeId());
        String question = "부산에서 야외 체류를 줄이고 싶어요";

        var sources = regulations.retrieve(question, "BUSAN");
        if (sources.isEmpty()) {
            sources = List.of(new RegulationSource(
                    "cdc-vaccine-storage", "CDC Vaccine Storage and Handling",
                    "https://www.cdc.gov/vaccines/hcp/storage-handling/index.html",
                    "2026-07-14", "보관", "US", "권장 온도와 기록을 확인한다."));
        }
        var narration = narrator.explain(new NarrationContext(
                question, plan, candidate, comparison, sources)).orElseThrow();
        Set<String> allowedSources = sources.stream().map(RegulationSource::id).collect(Collectors.toSet());

        System.out.println("live-ai-source-count=" + sources.size());
        assertThat(narration.placeId()).isEqualTo(candidate.placeId());
        assertThat(narration.sourceIds()).isNotEmpty().allMatch(allowedSources::contains);
        assertThat(narration.reason()).isNotBlank()
                .matches(reason -> reason.codePoints().noneMatch(Character::isDigit));
    }
}
