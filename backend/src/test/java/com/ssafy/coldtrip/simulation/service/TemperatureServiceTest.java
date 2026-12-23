package com.ssafy.coldtrip.simulation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ssafy.coldtrip.simulation.domain.TemperatureConditions;
import com.ssafy.coldtrip.simulation.domain.TemperatureSample;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

@DisplayName("보냉 조건에 따른 예상 온도")
class TemperatureServiceTest {
    private final TemperatureService service = new TemperatureService();

    @Test
    @DisplayName("30분에 냉매가 끝나면 0도까지 내려간 뒤 20도 외기에서 다시 올라간다")
    void recordsColdAndHotExtremes() {
        // given: 30분마다 주변과 온도 차가 절반으로 줄어든다.
        var input = new TemperatureConditions(4, 2, 8, -4, 30, 30);

        // when
        var curve = service.calculate(input, 20, 75);

        // then
        assertEquals(List.of(0, 30, 60, 75), curve.samples().stream().map(TemperatureSample::elapsedMinutes).toList());
        assertEquals(0, curve.minTempC());
        assertEquals(10, curve.samples().get(2).temperatureC());
        assertTrue(curve.freezeRisk());
        assertTrue(curve.heatRisk());
    }

    @Test
    @DisplayName("표시 하한에서 출발해 상한에 정확히 도달하면 범위 이탈이 없다")
    void includesBothLimits() {
        // given
        var input = new TemperatureConditions(2, 2, 8, 0, 0, 60);

        // when
        var curve = service.calculate(input, 14, 60);

        // then
        assertEquals(8, curve.maxTempC());
        assertFalse(curve.belowRange());
        assertFalse(curve.heatRisk());
    }

    @Test
    @DisplayName("온도 차가 절반이 되는 시간은 0분일 수 없다")
    void rejectsZeroHalfTime() {
        // given
        int halfMinutes = 0;

        // when
        Executable create = () -> new TemperatureConditions(5, 2, 8, 4, 30, halfMinutes);

        // then
        assertThrows(IllegalArgumentException.class, create);
    }
}
