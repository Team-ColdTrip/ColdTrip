package com.ssafy.coldtrip.report.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ssafy.coldtrip.report.dto.ReportDto;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import com.ssafy.coldtrip.ai.service.RegulationRetriever;
import com.ssafy.coldtrip.ai.service.RegulationSource;
import com.ssafy.coldtrip.ai.service.ReportAnswer;
import com.ssafy.coldtrip.ai.service.ReportNarration;
import com.ssafy.coldtrip.ai.service.ReportNarrationContext;
import com.ssafy.coldtrip.ai.service.ReportNarrator;
import com.ssafy.coldtrip.ai.service.ReportQuestionContext;
import com.ssafy.coldtrip.simulation.domain.AirportRisk;
import com.ssafy.coldtrip.simulation.domain.AirportSchedule;
import com.ssafy.coldtrip.simulation.domain.City;
import com.ssafy.coldtrip.simulation.domain.Itinerary;
import com.ssafy.coldtrip.simulation.domain.Location;
import com.ssafy.coldtrip.simulation.domain.Purchases;
import com.ssafy.coldtrip.simulation.domain.SimulationRoute;
import com.ssafy.coldtrip.simulation.domain.SimulationVerdict;
import com.ssafy.coldtrip.simulation.domain.Stop;
import com.ssafy.coldtrip.simulation.domain.TemperatureConditions;
import com.ssafy.coldtrip.simulation.domain.TemperatureSample;
import com.ssafy.coldtrip.simulation.domain.TravelMode;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import com.ssafy.coldtrip.simulation.service.SimulateTrip;
import com.ssafy.coldtrip.simulation.service.TemperatureService;
import org.junit.jupiter.api.Test;

class ReportServiceTest {
    private static final RegulationSource SOURCE = new RegulationSource(
            "kr-cabin-medicine", "국토교통부 · 액체·분무·겔류 등 항공기내 휴대 반입 금지물질 운영기준",
            "https://www.law.go.kr/", "2026-12-19", "기내 반입", "BUSAN",
            "부산 출발 국제선에서 액체 의약품의 기내 반입 예외를 요청할 때는 증빙서류를 제시한다.");

    private final AtomicReference<ReportNarration> narration = new AtomicReference<>();
    private final AtomicReference<ReportAnswer> answer = new AtomicReference<>();
    private final AtomicReference<ReportNarrationContext> lastContext = new AtomicReference<>();
    private final ReportNarrator narrator = new ReportNarrator() {
        @Override
        public Optional<ReportNarration> diagnose(ReportNarrationContext context) {
            lastContext.set(context);
            return Optional.ofNullable(narration.get());
        }

        @Override
        public Optional<ReportAnswer> answer(ReportQuestionContext context) {
            return Optional.ofNullable(answer.get());
        }
    };
    private final RegulationRetriever retriever = (question, city) -> List.of(SOURCE);
    private final GearCatalog gears = new GearCatalog();

    @Test
    void returnsOkAdviceWithJavaFactsGearActionsAndChecklist() {
        narration.set(new ReportNarration(
                "부산 일정은 위험 판정이에요.",
                List.of(SOURCE.id()), "보냉 장비를 확인하세요."));

        var response = service(request -> response(SimulationVerdict.DANGER, 30))
                .advice(new ReportDto.Request(request(), "tirzepatide", false, 3, "ice"));

        assertThat(response.status()).isEqualTo(ReportDto.Status.OK);
        assertThat(response.diagnosis()).contains("위험 판정");
        assertThat(response.guide()).contains("보냉 장비");
        assertThat(response.sources()).containsExactly(SOURCE);
        assertThat(response.gear().recommendedId()).isEqualTo("medical");
        assertThat(response.gear().options()).hasSize(4);
        assertThat(response.gear().options()).filteredOn(ReportDto.GearOption::recommended)
                .extracting(ReportDto.GearOption::id).containsExactly("medical");
        assertThat(response.actions()).extracting(ReportDto.Action::kind)
                .containsExactly("switch_gear", "trim_outdoor");
        assertThat(response.checklist()).hasSize(4);
        assertThat(response.metrics().totalMinutes()).isEqualTo(180);
        assertThat(response.metrics().above8Minutes()).isEqualTo(62);
        assertThat(lastContext.get().facts().cityName()).isEqualTo("부산");
        assertThat(lastContext.get().facts().coolerName()).isEqualTo("일반 아이스팩");
    }

    @Test
    void fallsBackWhenModelUsesUnknownNumberOrUnprovidedSource() {
        narration.set(new ReportNarration("기온이 17도 내려갔어요.", List.of(SOURCE.id())));
        var wrongNumber = service(request -> response(SimulationVerdict.CAUTION, 30))
                .advice(new ReportDto.Request(request(), "tirzepatide", false, 3, "ice"));
        assertThat(wrongNumber.status()).isEqualTo(ReportDto.Status.FALLBACK);
        assertThat(wrongNumber.diagnosis()).doesNotContain("17도");

        narration.set(new ReportNarration("보관 기준을 확인하세요.", List.of("unknown")));
        var wrongSource = service(request -> response(SimulationVerdict.CAUTION, 30))
                .advice(new ReportDto.Request(request(), "tirzepatide", false, 3, "ice"));
        assertThat(wrongSource.status()).isEqualTo(ReportDto.Status.FALLBACK);
    }

    @Test
    void fallsBackWhenNarratorIsUnavailableOrSlow() {
        var unavailable = service(request -> response(SimulationVerdict.SAFE, 90))
                .advice(new ReportDto.Request(request(), "insulin", false, 1, "medical"));
        assertThat(unavailable.status()).isEqualTo(ReportDto.Status.FALLBACK);
        assertThat(unavailable.diagnosis()).contains("냉장 구간");

        ReportNarrator slow = new ReportNarrator() {
            @Override
            public Optional<ReportNarration> diagnose(ReportNarrationContext context) {
                try {
                    Thread.sleep(2_000);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
                return Optional.of(new ReportNarration("늦게 도착한 설명", List.of()));
            }

            @Override
            public Optional<ReportAnswer> answer(ReportQuestionContext context) {
                return Optional.empty();
            }
        };
        var timedOut = new ReportService(request -> response(SimulationVerdict.SAFE, 90), retriever, slow, gears,
                Duration.ofMillis(20)).advice(new ReportDto.Request(request(), "insulin", false, 1, "medical"));
        assertThat(timedOut.status()).isEqualTo(ReportDto.Status.FALLBACK);
        assertThat(timedOut.diagnosis()).doesNotContain("늦게 도착한 설명");
    }

    @Test
    void recommendsTumblerForLongTrips() {
        var response = service(request -> longResponse())
                .advice(new ReportDto.Request(request(), "tirzepatide", true, 2, "medical"));

        assertThat(response.metrics().totalMinutes()).isEqualTo(720);
        assertThat(response.gear().recommendedId()).isEqualTo("tumbler");
        assertThat(response.gear().summary()).contains("보냉 텀블러");
    }

    @Test
    void answerReturnsOkForValidatedModelAnswerAndFallbackOtherwise() {
        answer.set(new ReportAnswer("위탁 수하물은 비행 중 얼 수 있으니 기내 가방에 직접 들고 타세요.",
                List.of(SOURCE.id())));
        var ok = service(request -> response(SimulationVerdict.CAUTION, 30))
                .answer(new ReportDto.QuestionRequest(request(), "tirzepatide", false, 3, "ice", "위탁 수하물은 괜찮나요?"));
        assertThat(ok.status()).isEqualTo(ReportDto.Status.OK);
        assertThat(ok.answer()).contains("기내 가방");
        assertThat(ok.sources()).containsExactly(SOURCE);

        answer.set(null);
        var fallback = service(request -> response(SimulationVerdict.CAUTION, 30))
                .answer(new ReportDto.QuestionRequest(request(), "tirzepatide", false, 3, "ice", "호텔 냉장고는 어떻게 하나요?"));
        assertThat(fallback.status()).isEqualTo(ReportDto.Status.FALLBACK);
        assertThat(fallback.answer()).contains("문 쪽 선반");
    }

    @Test
    void fallsBackWhenNoRegulationSourceIsAvailable() {
        narration.set(new ReportNarration("공항 여유 30분을 확인하세요.", List.of()));
        var service = new ReportService(request -> response(SimulationVerdict.DANGER, 30),
                (question, city) -> List.of(), narrator, gears, Duration.ofSeconds(1));

        var response = service.advice(new ReportDto.Request(request(), "tirzepatide", false, 3, "ice"));

        assertThat(response.status()).isEqualTo(ReportDto.Status.FALLBACK);
        assertThat(response.sources()).isEmpty();
        assertThat(response.diagnosis()).contains("예상 약 온도");
    }
    @Test
    void rejectsMissingPlanOrBlankQuestion() {
        var service = service(request -> response(SimulationVerdict.SAFE, 90));
        assertThrows(IllegalArgumentException.class,
                () -> service.advice(new ReportDto.Request(null, "insulin", false, 1, "medical")));
        assertThrows(IllegalArgumentException.class, () -> service.answer(
                new ReportDto.QuestionRequest(request(), "insulin", false, 1, "medical", " ")));
    }

    @Test
    void computesThresholdCrossingsWithTheExponentialCurve() {
        assertThat(adviceFor(List.of(sample(0, 5), sample(60, 9)),
                new TemperatureConditions(5, 2, 8, 13, 0, 60)).metrics().above8Minutes()).isEqualTo(19);
        assertThat(adviceFor(List.of(sample(0, 9), sample(60, 5)),
                new TemperatureConditions(9, 2, 8, 1, 0, 60)).metrics().above8Minutes()).isEqualTo(12);
        assertThat(adviceFor(List.of(sample(0, 9), sample(60, 9)),
                new TemperatureConditions(9, 2, 8, 9, 0, 60)).metrics().above8Minutes()).isEqualTo(60);
        assertThat(adviceFor(List.of(sample(0, 5), sample(60, 8)),
                new TemperatureConditions(5, 2, 8, 11, 0, 60)).metrics().above8Minutes()).isZero();
        assertThat(adviceFor(List.of(sample(0, 8), sample(60, 11)),
                new TemperatureConditions(8, 2, 8, 14, 0, 60)).metrics().above8Minutes()).isEqualTo(60);
        assertThat(adviceFor(List.of(sample(0, 5)),
                new TemperatureConditions(5, 2, 8, 13, 0, 60)).metrics().above8Minutes()).isZero();
    }

    @Test
    void countsOnlyTheTimeBelowZero() {
        var advice = adviceFor(List.of(sample(0, 2), sample(60, -1)),
                new TemperatureConditions(2, 2, 8, -4, 60, 60));

        assertThat(advice.metrics().freezeMinutes()).isEqualTo(25);
    }

    @Test
    void splitsTheCrossingAtTheRefrigerantEndBoundary() {
        var conditions = new TemperatureConditions(5, 2, 8, 4, 30, 60);
        var samples = new TemperatureService().calculate(conditions, 20, 60).samples();

        assertThat(adviceFor(samples, conditions).metrics().above8Minutes()).isEqualTo(9);
    }

    @Test
    void fallbackAndGearTextDoNotPromiseSecurityOrPerformance() {
        var response = service(request -> response(SimulationVerdict.DANGER, 30))
                .advice(new ReportDto.Request(request(), "tirzepatide", false, 3, "ice"));

        assertThat(response.checklist()).extracting(ReportDto.ChecklistItem::text)
                .allMatch(text -> !text.contains("반드시 기내"));
        assertThat(response.actions()).extracting(ReportDto.Action::impactPreview)
                .allMatch(text -> !text.contains("2~8℃ 유지") && !text.contains("안정적인 온도 유지"));
        assertThat(response.gear().options()).extracting(ReportDto.GearOption::securityRule)
                .allMatch(text -> !text.contains("바로 통과") && !text.contains("대부분"));
        assertThat(response.gear().options()).extracting(ReportDto.GearOption::prosCons)
                .allMatch(text -> !text.contains("얼지 않") && !text.contains("버텨주"));

        answer.set(null);
        var fallback = service(request -> response(SimulationVerdict.CAUTION, 30)).answer(
                new ReportDto.QuestionRequest(request(), "tirzepatide", false, 3, "ice", "보안검색은 어떻게 하나요?"));
        assertThat(fallback.answer()).doesNotContain("통과할 수 있어요", "완전히 얼어").contains("항공사");
    }

    @Test
    void rejectsAirportMarginsAndUngroundedGuidance() {
        narration.set(new ReportNarration("공항 여유 20분이에요. 보냉 장비를 확인하세요.", List.of(SOURCE.id())));
        var wrongSign = service(request -> response(SimulationVerdict.DANGER, -20))
                .advice(new ReportDto.Request(request(), "tirzepatide", false, 3, "ice"));
        assertThat(wrongSign.status()).isEqualTo(ReportDto.Status.FALLBACK);
        assertThat(wrongSign.diagnosis()).doesNotContain("공항 여유", "20분");

        narration.set(new ReportNarration("공항 여유 -20분이에요. 보냉 장비를 확인하세요.", List.of(SOURCE.id())));
        var signed = service(request -> response(SimulationVerdict.DANGER, -20))
                .advice(new ReportDto.Request(request(), "tirzepatide", false, 3, "ice"));
        assertThat(signed.status()).isEqualTo(ReportDto.Status.FALLBACK);

        for (String guide : List.of("왕복 일정입니다.", "체류 시간이 9999분입니다.")) {
            narration.set(new ReportNarration("보냉 장비를 확인하세요.", List.of(SOURCE.id()), guide));
            var result = service(request -> response(SimulationVerdict.DANGER, -20))
                    .advice(new ReportDto.Request(request(), "other", false, 1, "ice"));
            assertThat(result.status()).isEqualTo(ReportDto.Status.FALLBACK);
            assertThat(result.guide()).isNull();
        }
    }

    private ReportDto.Advice adviceFor(List<TemperatureSample> samples, TemperatureConditions conditions) {
        double min = samples.stream().mapToDouble(TemperatureSample::temperatureC).min().orElse(0);
        double max = samples.stream().mapToDouble(TemperatureSample::temperatureC).max().orElse(0);
        var simulated = new SimulationResponse(SimulationVerdict.DANGER, LocalDateTime.of(2026, 12, 20, 12, 30),
                30, AirportRisk.CAUTION, false, false, false, min, max, samples, true, true, false,
                new SimulationResponse.Weather(20.0, false), null);
        return service(request -> simulated)
                .advice(new ReportDto.Request(request(conditions), "tirzepatide", false, 1, "medical"));
    }

    private static TemperatureSample sample(int minutes, double temperature) {
        return new TemperatureSample(minutes, temperature);
    }
    private ReportService service(SimulateTrip simulate) {
        return new ReportService(simulate, retriever, narrator, gears, Duration.ofSeconds(1));
    }

    private static SimulationResponse response(SimulationVerdict verdict, long margin) {
        var samples = List.of(new TemperatureSample(0, 5.0), new TemperatureSample(60, 7.4),
                new TemperatureSample(120, 9.2), new TemperatureSample(180, 6.0));
        return new SimulationResponse(verdict, LocalDateTime.of(2026, 12, 20, 12, 30), margin, AirportRisk.CAUTION,
                false, false, true, 5.0, 9.2, samples, true, true, false,
                new SimulationResponse.Weather(20.0, false), null);
    }

    private static SimulationResponse longResponse() {
        var samples = List.of(new TemperatureSample(0, 5.0), new TemperatureSample(720, 5.0));
        return new SimulationResponse(SimulationVerdict.SAFE, LocalDateTime.of(2026, 12, 20, 20, 0), 90,
                AirportRisk.SAFE, false, false, false, 5.0, 5.0, samples, true, true, false,
                new SimulationResponse.Weather(20.0, false), null);
    }

    private static SimulationRequest request() {
        return request(new TemperatureConditions(5, 2, 8, 5, 240, 60));
    }

    private static SimulationRequest request(TemperatureConditions conditions) {
        var route = new SimulationRoute(new Itinerary(
                new Location(35.1578, 129.0596),
                List.of(new Stop(new Location(35.1587, 129.1604), 70)),
                new Location(35.1710, 128.9460)), null);
        return new SimulationRequest(City.BUSAN, TravelMode.BRING_RETURN,
                LocalDateTime.of(2026, 12, 20, 8, 0),
                new AirportSchedule(LocalDateTime.of(2026, 12, 20, 11, 0), LocalDateTime.of(2026, 12, 20, 12, 0)),
                LocalDateTime.of(2026, 12, 20, 13, 0), 60, 0,
                conditions,
                new Purchases(BigDecimal.ZERO, BigDecimal.ZERO), route, null);
    }
}
