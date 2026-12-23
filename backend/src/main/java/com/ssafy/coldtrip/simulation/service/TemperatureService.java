package com.ssafy.coldtrip.simulation.service;

import com.ssafy.coldtrip.simulation.domain.TemperatureConditions;
import com.ssafy.coldtrip.simulation.domain.TemperatureCurve;
import com.ssafy.coldtrip.simulation.domain.TemperatureSample;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class TemperatureService {

    /** 시작, 매시간, 냉매 효과 종료, 귀가 시점을 포함해 구간 경계의 극값도 보존한다. */
    public TemperatureCurve calculate(TemperatureConditions input, double ambientC, int minutes) {
        if (minutes < 0 || minutes > 60 * 24 * 31 || !Double.isFinite(ambientC)) {
            throw new IllegalArgumentException("모의 기간은 최대 31일이며 유효한 외기온이 필요합니다.");
        }
        List<TemperatureSample> samples = new ArrayList<>();
        double temperature = input.initialC();
        double min = temperature;
        double max = temperature;
        int elapsed = 0;
        samples.add(new TemperatureSample(0, temperature));

        while (elapsed < minutes) {
            boolean cooling = elapsed < input.packMinutes();
            int next = Math.min(minutes, (elapsed / 60 + 1) * 60);
            if (cooling) {
                next = Math.min(next, input.packMinutes());
            }
            double target = cooling ? input.packC() : ambientC;
            temperature = approach(temperature, target, next - elapsed, input.halfMinutes());
            min = Math.min(min, temperature);
            max = Math.max(max, temperature);
            samples.add(new TemperatureSample(next, temperature));
            elapsed = next;
        }
        return new TemperatureCurve(List.copyOf(samples), min, max, min <= 0, min < input.lowerC(), max > input.upperC());
    }

    /** 뉴턴 냉각 모델로 일정한 주변 온도에 가까워지는 과정을 근사한다. */
    private double approach(double current, double target, int minutes, int halfMinutes) {
        double remaining = Math.pow(0.5, (double) minutes / halfMinutes);
        return current * remaining + target * (1 - remaining);
    }
}
