package com.ssafy.coldtrip.simulation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.RouteInfo;
import com.ssafy.coldtrip.simulation.ColdChainTimelineService.AirportRisk;
import com.ssafy.coldtrip.simulation.ColdChainTimelineService.AirportSchedule;
import com.ssafy.coldtrip.simulation.ColdChainTimelineService.Itinerary;
import com.ssafy.coldtrip.simulation.ColdChainTimelineService.Location;
import com.ssafy.coldtrip.simulation.ColdChainTimelineService.Stop;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("공항 도착 시간과 수속 마감 위험도 계산")
class ColdChainTimelineServiceTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 14, 13, 30);
    private static final Location HOTEL = new Location(35.16, 129.06);
    private static final Location AIRPORT = new Location(35.18, 128.94);

    private final ExternalDataPort externalData = mock(ExternalDataPort.class);
    private final ColdChainTimelineService service = new ColdChainTimelineService(externalData);

    @Test
    @DisplayName("이동과 체류 시간을 합산하고 중간 구간의 대체값 사용 여부를 반영한다")
    void addsTravelAndStayTimesInOrder() {
        // given
        Location cafe = new Location(35.15, 129.08);
        Location market = new Location(35.10, 129.03);
        route(HOTEL, cafe, 25, false);
        route(cafe, market, 20, true);
        route(market, AIRPORT, 25, false);
        var stops = List.of(new Stop(cafe, 40), new Stop(market, 20));
        var itinerary = new Itinerary(HOTEL, stops, AIRPORT);
        var schedule = new AirportSchedule(START.plusMinutes(80), START.plusMinutes(150));

        // when
        var result = service.calculate(START, schedule, itinerary);

        // then
        assertEquals(START.plusMinutes(130), result.arrivalAt());
        assertEquals(Duration.ofMinutes(20), result.margin());
        assertEquals(AirportRisk.CAUTION, result.airportRisk());
        assertTrue(result.degradedMode());
    }

    @DisplayName("권장 도착 시각과 수속 마감 시각을 기준으로 위험도를 판정한다")
    @ParameterizedTest(name = "{0} 도착 → 마감까지 {1}분, {2}")
    @CsvSource({
        "15:59, 71, SAFE",
        "16:00, 70, SAFE",
        "16:01, 69, CAUTION",
        "17:09, 1, CAUTION",
        "17:10, 0, DANGER",
        "17:11, -1, DANGER"
    })
    void comparesTerminalArrivalWithFlightSchedule(LocalTime arrival, long minutes, AirportRisk risk) {
        // given
        // 에어부산 부산 출발 국제선 18:00 예시. 권장 도착 16:00, 수속 마감 17:10.
        route(HOTEL, AIRPORT, 30, false);
        var date = START.toLocalDate();
        var schedule = new AirportSchedule(date.atTime(16, 0), date.atTime(17, 10));
        var departure = date.atTime(arrival).minusMinutes(30);
        var itinerary = new Itinerary(HOTEL, List.of(), AIRPORT);

        // when
        var result = service.calculate(departure, schedule, itinerary);

        // then
        assertEquals(minutes, result.margin().toMinutes());
        assertEquals(risk, result.airportRisk());
        assertFalse(result.degradedMode());
    }

    @DisplayName("권장 도착 시각이 수속 마감과 같거나 늦으면 일정을 거부한다")
    @ParameterizedTest(name = "권장 도착 13:30, 수속 마감 {0}")
    @CsvSource({"13:30", "13:29"})
    void rejectsInconsistentSchedule(LocalTime deadline) {
        // given
        var cutoff = START.toLocalDate().atTime(deadline);

        // when
        Executable createSchedule = () -> new AirportSchedule(START, cutoff);

        // then
        assertThrows(IllegalArgumentException.class, createSchedule);
    }

    @Test
    @DisplayName("자정을 넘기면 다음 날 도착으로 계산하고 마지막 구간의 대체값 사용을 표시한다")
    void keepsTheDateAndFallbackFlagOnTheLastLeg() {
        // given
        route(HOTEL, AIRPORT, 30, true);
        var departure = START.withHour(23).withMinute(50);
        var cutoff = LocalDateTime.of(2026, 12, 15, 0, 30);
        var schedule = new AirportSchedule(cutoff.minusMinutes(30), cutoff);
        var itinerary = new Itinerary(HOTEL, List.of(), AIRPORT);

        // when
        var result = service.calculate(departure, schedule, itinerary);

        // then
        assertEquals(cutoff.minusMinutes(10), result.arrivalAt());
        assertTrue(result.degradedMode());
    }

    @Test
    @DisplayName("체류 시간이 음수인 경유지를 거부한다")
    void rejectsNegativeStayTime() {
        // given
        int stayMinutes = -1;

        // when
        Executable createStop = () -> new Stop(HOTEL, stayMinutes);

        // then
        assertThrows(IllegalArgumentException.class, createStop);
    }

    @Test
    @DisplayName("외부 경로 조회가 음수 이동 시간을 반환하면 계산을 중단한다")
    void rejectsNegativeTravelTime() {
        // given
        route(HOTEL, AIRPORT, -1, false);
        var itinerary = new Itinerary(HOTEL, List.of(), AIRPORT);
        var schedule = new AirportSchedule(START, START.plusHours(1));

        // when
        Executable calculate = () -> service.calculate(START, schedule, itinerary);

        // then
        assertThrows(IllegalStateException.class, calculate);
    }

    private void route(Location from, Location to, int minutes, boolean fallback) {
        when(externalData.getRouteTime(from.latitude(), from.longitude(), to.latitude(), to.longitude()))
                .thenReturn(new RouteInfo(minutes, fallback));
    }
}
