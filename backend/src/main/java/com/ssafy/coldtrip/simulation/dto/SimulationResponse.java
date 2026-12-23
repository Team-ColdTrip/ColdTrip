package com.ssafy.coldtrip.simulation.dto;

import com.ssafy.coldtrip.external.port.WeatherInfo;
import com.ssafy.coldtrip.simulation.domain.AirportRisk;
import com.ssafy.coldtrip.simulation.domain.CustomsResult;
import com.ssafy.coldtrip.simulation.domain.SimulationVerdict;
import com.ssafy.coldtrip.simulation.domain.TemperatureCurve;
import com.ssafy.coldtrip.simulation.domain.TemperatureSample;
import com.ssafy.coldtrip.simulation.domain.Timeline;
import java.time.LocalDateTime;
import java.util.List;

/** 최상위는 변경 후 결과다. 기존 동선이 있으면 before와 비교할 수 있다. */
public record SimulationResponse(
        SimulationVerdict verdict,
        LocalDateTime arrivalAt,
        long airportMarginMin,
        AirportRisk airportRisk,
        boolean freezeRisk,
        boolean belowRange,
        boolean heatRisk,
        double minTempC,
        double maxTempC,
        List<TemperatureSample> samples,
        boolean customsApplicable,
        boolean customsCompliant,
        boolean degradedMode,
        Weather weather,
        SimulationResponse before) {

    /** 한 동선의 계산 결과를 API 응답으로 펼친다. before는 비교할 기존 동선이 있을 때만 채운다. */
    public static SimulationResponse from(SimulationVerdict verdict, Timeline timeline, TemperatureCurve curve,
                                          CustomsResult customs, boolean degradedMode, WeatherInfo weather,
                                          SimulationResponse before) {
        return new SimulationResponse(
                verdict,
                timeline.arrivalAt(),
                timeline.margin().toMinutes(),
                timeline.airportRisk(),
                curve.freezeRisk(),
                curve.belowRange(),
                curve.heatRisk(),
                curve.minTempC(),
                curve.maxTempC(),
                curve.samples(),
                customs.applicable(),
                customs.compliant(),
                degradedMode,
                new Weather(weather.temperatureCelsius(), weather.degradedMode()),
                before);
    }

    public record Weather(double temperatureCelsius, boolean degradedMode) {
    }
}
