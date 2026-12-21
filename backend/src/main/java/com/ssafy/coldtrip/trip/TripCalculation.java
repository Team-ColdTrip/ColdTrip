package com.ssafy.coldtrip.trip;

import com.ssafy.coldtrip.external.port.ExchangeRateInfo;
import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.RouteInfo;
import com.ssafy.coldtrip.external.port.WeatherInfo;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.service.ColdChainTimelineService;
import com.ssafy.coldtrip.simulation.service.CustomsService;
import com.ssafy.coldtrip.simulation.service.SimulationService;
import com.ssafy.coldtrip.simulation.service.TemperatureService;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

@Component
public class TripCalculation {
    private final ExternalDataPort external;
    private final ColdChainTimelineService timeline;
    private final TemperatureService temperature;

    public TripCalculation(ExternalDataPort external, ColdChainTimelineService timeline, TemperatureService temperature) {
        this.external = external;
        this.timeline = timeline;
        this.temperature = temperature;
    }

    // 요청마다 별도로 기록한다. 저장 직전에 외부 API를 다시 부르면 판정에 쓴 값과 달라질 수 있다.
    TripDto.Result calculate(SimulationRequest request) {
        var inputs = new RecordingPort(external);
        var engine = new SimulationService(timeline, temperature, new CustomsService(inputs), inputs);
        var report = engine.simulate(request);
        return new TripDto.Result(report, inputs.forecast, inputs.rate);
    }

    private static final class RecordingPort implements ExternalDataPort {
        private final ExternalDataPort source;
        private double forecast;
        private BigDecimal rate;

        RecordingPort(ExternalDataPort source) {
            this.source = source;
        }

        @Override
        public WeatherInfo getForecastTemp(String city, LocalDate date) {
            var weather = source.getForecastTemp(city, date);
            forecast = weather.temperatureCelsius();
            return weather;
        }

        @Override
        public ExchangeRateInfo getJpyToUsdRate() {
            var exchange = source.getJpyToUsdRate();
            rate = exchange.usdPerJpy();
            return exchange;
        }

        @Override
        public RouteInfo getRouteTime(double lat, double lng, double endLat, double endLng) {
            return source.getRouteTime(lat, lng, endLat, endLng);
        }
    }
}
