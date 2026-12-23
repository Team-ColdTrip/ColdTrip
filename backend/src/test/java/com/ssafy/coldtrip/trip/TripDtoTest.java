package com.ssafy.coldtrip.trip;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.coldtrip.simulation.domain.SimulationVerdict;
import com.ssafy.coldtrip.simulation.domain.TemperatureSample;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class TripDtoTest {
    @Test
    void ignoresFloatingPointSerializationNoiseWhenComparingReports() {
        var saved = new TripDto.Result(report(3.113624055897058), 12.4, null);
        var latest = new TripDto.Result(report(3.1136240558970574), 12.4, null);

        assertThat(saved.compare(latest)).isEqualTo(TripDto.Status.CURRENT);
    }

    @Test
    void stillDetectsMeaningfulTemperatureChanges() {
        var saved = new TripDto.Result(report(3.113), 12.4, null);
        var latest = new TripDto.Result(report(3.114), 12.4, null);

        assertThat(saved.compare(latest)).isEqualTo(TripDto.Status.STALE);
    }

    private static SimulationResponse report(double sampleTemperature) {
        return new SimulationResponse(
                SimulationVerdict.SAFE,
                LocalDateTime.of(2026, 12, 23, 11, 41),
                0,
                null,
                false,
                false,
                false,
                sampleTemperature,
                5.0,
                List.of(
                        new TemperatureSample(0, 5.0),
                        new TemperatureSample(41, sampleTemperature)),
                false,
                true,
                false,
                new SimulationResponse.Weather(12.4, false),
                null);
    }
}
