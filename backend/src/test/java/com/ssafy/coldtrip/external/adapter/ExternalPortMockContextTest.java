package com.ssafy.coldtrip.external.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.external.port.ExchangeRateInfo;
import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.RouteInfo;
import com.ssafy.coldtrip.external.port.WeatherInfo;
import com.ssafy.coldtrip.simulation.controller.SimulationController;
import com.ssafy.coldtrip.simulation.domain.AirportSchedule;
import com.ssafy.coldtrip.simulation.domain.City;
import com.ssafy.coldtrip.simulation.domain.Itinerary;
import com.ssafy.coldtrip.simulation.domain.Location;
import com.ssafy.coldtrip.simulation.domain.Purchases;
import com.ssafy.coldtrip.simulation.domain.SimulationRoute;
import com.ssafy.coldtrip.simulation.domain.TemperatureConditions;
import com.ssafy.coldtrip.simulation.domain.TravelMode;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.service.ColdChainTimelineService;
import com.ssafy.coldtrip.simulation.service.CustomsService;
import com.ssafy.coldtrip.simulation.service.SimulationService;
import com.ssafy.coldtrip.simulation.service.TemperatureService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

/** 실제 어댑터 활성화 상태에서도 포트를 Mock으로 교체해 Controller→Service 흐름을 검증한다. */
@SpringJUnitConfig({CachedExternalDataAdapter.class, StubExternalDataAdapter.class, SimulationController.class,
        SimulationService.class, ColdChainTimelineService.class, CustomsService.class, TemperatureService.class})
@TestPropertySource(properties = "coldtrip.external.enabled=true")
class ExternalPortMockContextTest {

    @MockitoBean
    private ExternalDataPort external;

    @Autowired
    private SimulationController controller;

    @Test
    void controllerUsesMockPortEvenWhenRealAdapterIsEnabled() {
        when(external.getForecastTemp(anyString(), any())).thenReturn(new WeatherInfo(5, false));
        when(external.getJpyToUsdRate()).thenReturn(new ExchangeRateInfo(new BigDecimal("0.0067"), false));
        when(external.getRouteTime(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(new RouteInfo(20, false));
        var start = LocalDateTime.of(2026, 12, 21, 10, 0);
        var route = new SimulationRoute(new Itinerary(new Location(35.1, 129.0),
                List.of(), new Location(35.2, 129.1)), null);
        var request = new SimulationRequest(City.TOKYO, TravelMode.BRING_RETURN, start,
                new AirportSchedule(start.plusHours(1), start.plusHours(2)), start.plusHours(3), 60, 0,
                new TemperatureConditions(5, 2, 8, 5, 240, 60),
                new Purchases(BigDecimal.ZERO, BigDecimal.ONE), route, route);
        assertThat(controller.simulate(request).data().degradedMode()).isFalse();
        verify(external).getForecastTemp("TOKYO", start.toLocalDate());
        verify(external).getJpyToUsdRate();
    }
}
