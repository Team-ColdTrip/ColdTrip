package com.ssafy.coldtrip.simulation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.RouteInfo;
import com.ssafy.coldtrip.external.port.WeatherInfo;
import com.ssafy.coldtrip.simulation.domain.AirportSchedule;
import com.ssafy.coldtrip.simulation.domain.City;
import com.ssafy.coldtrip.simulation.domain.Itinerary;
import com.ssafy.coldtrip.simulation.domain.Location;
import com.ssafy.coldtrip.simulation.domain.Purchases;
import com.ssafy.coldtrip.simulation.domain.SimulationRoute;
import com.ssafy.coldtrip.simulation.domain.ScenarioModifiers;
import com.ssafy.coldtrip.simulation.domain.SimulationVerdict;
import com.ssafy.coldtrip.simulation.domain.Stop;
import com.ssafy.coldtrip.simulation.domain.TemperatureConditions;
import com.ssafy.coldtrip.simulation.domain.TravelMode;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

@DisplayName("도시와 휴대 방식에 따른 귀국 동선 비교")
class SimulationServiceTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 14, 10, 0);
    private final ExternalDataPort external = mock(ExternalDataPort.class);
    private final SimulationService service = new SimulationService(new ColdChainTimelineService(external),
            new TemperatureService(), new CustomsService(external), external);

    @ParameterizedTest
    @EnumSource(City.class)
    @DisplayName("여섯 도시에서 지참은 이미 휴대한 60분에 비행 전 180분과 귀가 60분을 더한다")
    void bringsFromHome(City city) {
        // given
        var request = request(city, TravelMode.BRING_RETURN, route(10, null), null);

        // when
        var result = service.simulate(request);

        // then
        assertEquals(300, result.samples().getLast().elapsedMinutes());
        assertEquals(SimulationVerdict.SAFE, result.verdict());
        assertEquals(city != City.BUSAN, result.customsApplicable());
        assertTrue(result.degradedMode());
    }

    @ParameterizedTest
    @EnumSource(City.class)
    @DisplayName("수령지 체류를 줄이면 마감 충돌은 사라지지만 약을 더 오래 들고 있어야 한다")
    void comparesPickupRoutes(City city) {
        // given: 10시 출발, 10시 20분 수령지 도착, 12시 수속 마감
        var request = request(city, TravelMode.PICKUP_RETURN, route(10, 0), route(80, 0));

        // when
        var result = service.simulate(request);

        // then: 12시 공항 도착에서 10시 50분 도착으로 바뀐다.
        assertEquals(SimulationVerdict.DANGER, result.before().verdict());
        assertEquals(0, result.before().airportMarginMin());
        assertEquals(140, result.before().samples().getLast().elapsedMinutes());
        assertEquals(SimulationVerdict.SAFE, result.verdict());
        assertEquals(70, result.airportMarginMin());
        assertEquals(210, result.samples().getLast().elapsedMinutes());
        verify(external).getForecastTemp(city.name(), START.toLocalDate());
    }

    @Test
    void carryOnlyEndsAtDestinationAndCountsPickupFromStopDeparture() {
        var base = request(City.FUKUOKA, TravelMode.BRING_RETURN, route(10, null), null);
        var ground = new SimulationRequest(base.cityCode(), base.mode(), START, null, null, 0, 60,
                base.conditions(), base.purchases(), base.route(), null);
        var result = service.simulate(ground);
        assertEquals(110, result.samples().getLast().elapsedMinutes());
        assertEquals(null, result.airportRisk());
        assertTrue(!result.customsApplicable());
        var pickup = new SimulationRequest(base.cityCode(), TravelMode.PICKUP_RETURN, START, null, null, 0, 0,
                base.conditions(), base.purchases(), route(10, 0), null);
        assertEquals(20, service.simulate(pickup).samples().getLast().elapsedMinutes());
    }

    @Test
    @DisplayName("연착·폭염·보안 대기는 실제 노출 시간과 공항 여유·외기온에 반영된다")
    void appliesScenarioModifiers() {
        var base = request(City.BUSAN, TravelMode.BRING_RETURN, route(10, null), null);
        var modified = new SimulationRequest(base.cityCode(), base.mode(), base.departureAt(), base.schedule(),
                base.flightAt(), base.flightToHomeMinutes(), base.carriedMinutes(), base.conditions(),
                base.purchases(), base.route(), base.before(), new ScenarioModifiers(2, 5, 40));

        var baselineResult = service.simulate(base);
        var modifiedResult = service.simulate(modified);

        assertEquals(300, baselineResult.samples().getLast().elapsedMinutes());
        assertEquals(420, modifiedResult.samples().getLast().elapsedMinutes());
        assertEquals(70, baselineResult.airportMarginMin());
        assertEquals(10, modifiedResult.airportMarginMin());
        assertEquals(10, modifiedResult.weather().temperatureCelsius());
        assertTrue(modifiedResult.maxTempC() > baselineResult.maxTempC());
    }

    @Test
    @DisplayName("현지 수령인데 수령 경유지를 지정하지 않으면 거부한다")
    void requiresPickup() {
        // given
        var route = route(10, null);

        // when
        Executable create = () -> request(City.BUSAN, TravelMode.PICKUP_RETURN, route, null);

        // then
        assertThrows(IllegalArgumentException.class, create);
    }

    /** 각 이동은 20분이고 수령지 체류 시간만 달라지는 테스트 동선을 만든다. */
    private SimulationRoute route(int stay, Integer index) {
        when(external.getRouteTime(1, 1, 2, 2)).thenReturn(new RouteInfo(20, false));
        when(external.getRouteTime(2, 2, 3, 3)).thenReturn(new RouteInfo(20, false));
        var stop = new Stop(new Location(2, 2), stay);
        return new SimulationRoute(new Itinerary(new Location(1, 1), List.of(stop), new Location(3, 3)), index);
    }

    /** 외기와 초기 온도를 같게 두어 시간 변화만 관찰한다. */
    private SimulationRequest request(City city, TravelMode mode, SimulationRoute route, SimulationRoute before) {
        when(external.getForecastTemp(city.name(), START.toLocalDate())).thenReturn(new WeatherInfo(5, true));
        var schedule = new AirportSchedule(START.plusHours(1), START.plusHours(2));
        return new SimulationRequest(city, mode, START, schedule, START.plusHours(3), 60,
                mode == TravelMode.BRING_RETURN ? 60 : 0, new TemperatureConditions(5, 2, 8, 5, 0, 60),
                new Purchases(BigDecimal.ZERO, BigDecimal.ZERO), route, before);
    }
}
