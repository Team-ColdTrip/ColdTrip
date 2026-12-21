package com.ssafy.coldtrip.external.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atMostOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.simulation.domain.AirportSchedule;
import com.ssafy.coldtrip.simulation.domain.City;
import com.ssafy.coldtrip.simulation.domain.Itinerary;
import com.ssafy.coldtrip.simulation.domain.Location;
import com.ssafy.coldtrip.simulation.domain.Purchases;
import com.ssafy.coldtrip.simulation.domain.SimulationRoute;
import com.ssafy.coldtrip.simulation.domain.Stop;
import com.ssafy.coldtrip.simulation.domain.TemperatureConditions;
import com.ssafy.coldtrip.simulation.domain.TravelMode;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.service.ColdChainTimelineService;
import com.ssafy.coldtrip.simulation.service.CustomsService;
import com.ssafy.coldtrip.simulation.service.SimulationService;
import com.ssafy.coldtrip.simulation.service.TemperatureService;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.web.client.RestClientException;

class SimulationExternalBudgetTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final OsrmRouteClient route = mock(OsrmRouteClient.class);
    private final OpenMeteoWeatherClient weather = mock(OpenMeteoWeatherClient.class);
    private final FrankfurterExchangeClient exchange = mock(FrankfurterExchangeClient.class);

    @SuppressWarnings("unchecked")
    private SimulationService service(long budgetMs, long callMs) {
        when(redis.opsForValue()).thenReturn(mock(ValueOperations.class));
        var adapter = new CachedExternalDataAdapter(redis, route, weather, exchange,
                new StubExternalDataAdapter(), budgetMs, callMs, 100);
        return new SimulationService(new ColdChainTimelineService(adapter),
                new TemperatureService(), new CustomsService(adapter), adapter);
    }

    @Test
    void delayedAllProvidersReturnDegradedBeforeAndAfterWithinSharedBudget() {
        var service = service(600, 250);
        when(weather.fetchDailyMaxTemp(anyString(), any())).thenAnswer(invocation -> {
            Thread.sleep(5000);
            return 5.0;
        });
        when(exchange.fetchJpyToUsdRate()).thenAnswer(invocation -> {
            Thread.sleep(5000);
            return new BigDecimal("0.0067");
        });
        when(route.fetchRouteMinutes(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenAnswer(invocation -> {
                    Thread.sleep(5000);
                    return 20;
                });
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
            var response = service.simulate(request());
            assertThat(response.degradedMode()).isTrue();
            assertThat(response.before().degradedMode()).isTrue();
            assertThat(response.samples()).isNotEmpty();
        });
        verify(route, atMostOnce()).fetchRouteMinutes(anyDouble(), anyDouble(), anyDouble(), anyDouble());
        verify(redis.opsForValue(), never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void oneFailedRouteIsNotRetriedInBeforeAfterButNextSimulationCanRecover() {
        var service = service(3000, 1500);
        when(weather.fetchDailyMaxTemp(anyString(), any())).thenReturn(5.0);
        when(exchange.fetchJpyToUsdRate()).thenReturn(new BigDecimal("0.0067"));
        when(route.fetchRouteMinutes(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenThrow(new RestClientException("offline")).thenReturn(20);
        var first = service.simulate(request());
        assertThat(first.degradedMode()).isTrue();
        assertThat(first.before().degradedMode()).isTrue();
        // 각 4구간 × before/after에서도 실제 실패 호출은 한 번뿐이다.
        verify(route).fetchRouteMinutes(anyDouble(), anyDouble(), anyDouble(), anyDouble());
        var recovered = service.simulate(request());
        assertThat(recovered.degradedMode()).isFalse();
        assertThat(recovered.before().degradedMode()).isFalse();
        verify(route, times(9)).fetchRouteMinutes(anyDouble(), anyDouble(), anyDouble(), anyDouble());
    }

    private SimulationRequest request() {
        var start = LocalDateTime.of(2026, 12, 21, 10, 0);
        var stops = List.of(new Stop(new Location(35.11, 129.01), 1),
                new Stop(new Location(35.12, 129.02), 1), new Stop(new Location(35.13, 129.03), 1));
        var itinerary = new Itinerary(new Location(35.1, 129.0), stops, new Location(35.2, 129.1));
        var route = new SimulationRoute(itinerary, null);
        return new SimulationRequest(City.TOKYO, TravelMode.BRING_RETURN, start,
                new AirportSchedule(start.plusHours(2), start.plusHours(3)), start.plusHours(4), 60, 0,
                new TemperatureConditions(5, 2, 8, 5, 240, 60),
                new Purchases(BigDecimal.ZERO, BigDecimal.ONE), route, route);
    }
}
