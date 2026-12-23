package com.ssafy.coldtrip.simulation.service;

import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.ExternalRequestScope;
import com.ssafy.coldtrip.external.port.WeatherInfo;
import com.ssafy.coldtrip.simulation.domain.AirportRisk;
import com.ssafy.coldtrip.simulation.domain.AirportSchedule;
import com.ssafy.coldtrip.simulation.domain.CustomsResult;
import com.ssafy.coldtrip.simulation.domain.ScenarioModifiers;
import com.ssafy.coldtrip.simulation.domain.SimulationRoute;
import com.ssafy.coldtrip.simulation.domain.SimulationVerdict;
import com.ssafy.coldtrip.simulation.domain.TemperatureCurve;
import com.ssafy.coldtrip.simulation.domain.Timeline;
import com.ssafy.coldtrip.simulation.domain.TravelMode;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import java.time.Duration;
import org.springframework.stereotype.Service;

@Service
public class SimulationService implements SimulateTrip {
    private final ColdChainTimelineService timelineService;
    private final TemperatureService temperatureService;
    private final CustomsService customsService;
    private final ExternalDataPort external;

    public SimulationService(ColdChainTimelineService timelineService, TemperatureService temperatureService,
                             CustomsService customsService, ExternalDataPort external) {
        this.timelineService = timelineService;
        this.temperatureService = temperatureService;
        this.customsService = customsService;
        this.external = external;
    }

    /** 같은 기온과 환율로 두 동선을 비교한다. 기존 동선이 없으면 한 번만 계산한다. */
    @Override
    public SimulationResponse simulate(SimulationRequest request) {
        return ExternalRequestScope.call(() -> {
            var modifiers = request.modifiers();
            var weather = applyHeatwave(
                    external.getForecastTemp(request.cityCode().name(), request.departureAt().toLocalDate()),
                    modifiers.heatwaveDeltaC());
            var customs = request.schedule() == null ? new CustomsResult(false, true, false)
                    : customsService.evaluate(request.cityCode(), request.purchases());
            var before = request.before() == null ? null : evaluate(request, request.before(), weather, customs, null);
            return evaluate(request, request.route(), weather, customs, before);
        });
    }

    /** 공항 도착과 귀가까지의 온도를 계산하고 대체 데이터 사용 여부를 모은다. */
    private SimulationResponse evaluate(SimulationRequest request, SimulationRoute route, WeatherInfo weather,
                                      CustomsResult customs, SimulationResponse before) {
        var schedule = scenarioSchedule(request.schedule(), request.modifiers());
        var timeline = timelineService.calculate(request.departureAt(), schedule, route.itinerary());
        int minutes = exposureMinutes(request, route, timeline);
        var curve = temperatureService.calculate(request.conditions(), weather.temperatureCelsius(), minutes);
        boolean fallback = timeline.degradedMode() || weather.degradedMode() || customs.degradedMode();
        var overall = verdict(timeline.airportRisk(), curve, customs);
        return SimulationResponse.from(overall, timeline, curve, customs, fallback, weather, before);
    }

    private WeatherInfo applyHeatwave(WeatherInfo weather, double delta) {
        return delta == 0 ? weather : new WeatherInfo(weather.temperatureCelsius() + delta, weather.degradedMode());
    }

    private AirportSchedule scenarioSchedule(AirportSchedule schedule, ScenarioModifiers modifiers) {
        if (schedule == null) return null;
        long penalty = modifiers.securityDelayMinutes() + modifiers.flightDelayHours() * 10L;
        if (penalty == 0) return schedule;
        return new AirportSchedule(schedule.recommendedArrival().minusMinutes(penalty),
                schedule.checkInDeadline().minusMinutes(penalty));
    }

    /** 수령은 경유지 출발부터, 지참은 이전 휴대 시간까지 센다. 항공편을 놓친 경우에도 예정 귀가 구간을 가정한다. */
    private int exposureMinutes(SimulationRequest request, SimulationRoute route, Timeline timeline) {
        var start = request.mode() == TravelMode.BRING_RETURN
                ? request.departureAt().minusMinutes(request.carriedMinutes())
                : timeline.stopDepartures().get(route.pickupIndex());
        var end = timeline.arrivalAt();
        if (request.schedule() != null) {
            var flight = request.flightAt().plusHours(request.modifiers().flightDelayHours());
            if (flight.isAfter(end)) end = flight;
            end = end.plusMinutes(request.flightToHomeMinutes());
        }
        long minutes = Duration.between(start, end).toMinutes();
        if (minutes > 31 * 24 * 60) {
            throw new IllegalArgumentException("31일 이내의 일정을 입력하세요.");
        }
        return (int) minutes;
    }

    /** 마감 충돌과 온도 이탈은 위험, 권장 시각 초과나 면세 한도 초과는 주의로 표시한다. */
    private SimulationVerdict verdict(AirportRisk airport, TemperatureCurve curve, CustomsResult customs) {
        if (airport == AirportRisk.DANGER || curve.freezeRisk() || curve.belowRange() || curve.heatRisk()) {
            return SimulationVerdict.DANGER;
        }
        if (airport == AirportRisk.CAUTION || !customs.compliant()) {
            return SimulationVerdict.CAUTION;
        }
        return SimulationVerdict.SAFE;
    }
}
