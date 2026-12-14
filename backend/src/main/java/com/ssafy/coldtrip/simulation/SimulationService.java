package com.ssafy.coldtrip.simulation;

import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.WeatherInfo;
import com.ssafy.coldtrip.simulation.ColdChainTimelineService.AirportRisk;
import com.ssafy.coldtrip.simulation.ColdChainTimelineService.Timeline;
import com.ssafy.coldtrip.simulation.SimulationRequest.Mode;
import com.ssafy.coldtrip.simulation.SimulationRequest.Route;
import com.ssafy.coldtrip.simulation.TemperatureService.Curve;
import java.time.Duration;
import org.springframework.stereotype.Service;

@Service
public class SimulationService {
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
    public SimulationResult simulate(SimulationRequest request) {
        var weather = external.getForecastTemp(request.cityCode().name(), request.departureAt().toLocalDate());
        var customs = customsService.evaluate(request.cityCode(), request.purchases());
        var before = request.before() == null ? null : evaluate(request, request.before(), weather, customs, null);
        return evaluate(request, request.route(), weather, customs, before);
    }

    /** 공항 도착과 귀가까지의 온도를 계산하고 대체 데이터 사용 여부를 모은다. */
    private SimulationResult evaluate(SimulationRequest request, Route route, WeatherInfo weather,
                                      CustomsService.Result customs, SimulationResult before) {
        var timeline = timelineService.calculate(request.departureAt(), request.schedule(), route.itinerary());
        int minutes = exposureMinutes(request, route, timeline);
        var curve = temperatureService.calculate(request.conditions(), weather.temperatureCelsius(), minutes);
        boolean fallback = timeline.degradedMode() || weather.degradedMode() || customs.degradedMode();
        return new SimulationResult(verdict(timeline.airportRisk(), curve, customs), timeline.arrivalAt(),
                timeline.margin().toMinutes(), timeline.airportRisk(), curve.freezeRisk(), curve.belowRange(),
                curve.heatRisk(), curve.minTempC(), curve.maxTempC(), curve.samples(), customs.applicable(),
                customs.compliant(), fallback, before);
    }

    /** 수령은 경유지 출발부터, 지참은 이전 휴대 시간까지 센다. 항공편을 놓친 경우에도 예정 귀가 구간을 가정한다. */
    private int exposureMinutes(SimulationRequest request, Route route, Timeline timeline) {
        var start = request.mode() == Mode.BRING_RETURN
                ? request.departureAt().minusMinutes(request.carriedMinutes())
                : timeline.stopDepartures().get(route.pickupIndex());
        var flight = request.flightAt().isAfter(timeline.arrivalAt()) ? request.flightAt() : timeline.arrivalAt();
        long minutes = Duration.between(start, flight).toMinutes() + request.flightToHomeMinutes();
        if (minutes > 31 * 24 * 60) {
            throw new IllegalArgumentException("31일 이내의 일정을 입력하세요.");
        }
        return (int) minutes;
    }

    /** 마감 충돌과 온도 이탈은 위험, 권장 시각 초과나 면세 한도 초과는 주의로 표시한다. */
    private AirportRisk verdict(AirportRisk airport, Curve curve, CustomsService.Result customs) {
        if (airport == AirportRisk.DANGER || curve.freezeRisk() || curve.belowRange() || curve.heatRisk()) {
            return AirportRisk.DANGER;
        }
        if (airport == AirportRisk.CAUTION || !customs.compliant()) {
            return AirportRisk.CAUTION;
        }
        return AirportRisk.SAFE;
    }
}
