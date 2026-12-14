package com.ssafy.coldtrip.simulation;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class TemperatureService {

    /** 제품 표시 범위와 장비의 가정값. halfMinutes는 주변과의 온도 차가 절반이 되는 시간이다. */
    public record Conditions(double initialC, double lowerC, double upperC,
                             double packC, int packMinutes, int halfMinutes) {
        public Conditions {
            if (!Double.isFinite(initialC) || !Double.isFinite(lowerC) || !Double.isFinite(upperC)
                    || !Double.isFinite(packC) || lowerC >= upperC || packMinutes < 0 || halfMinutes <= 0) {
                throw new IllegalArgumentException("보관 범위와 장비 조건을 확인하세요.");
            }
        }
    }

    public record Sample(int elapsedMinutes, double temperatureC) { }

    /** 위험은 모의 온도의 기준 이탈을 뜻하며 실제 의약품 상태를 보증하지 않는다. */
    public record Curve(List<Sample> samples, double minTempC, double maxTempC,
                        boolean freezeRisk, boolean belowRange, boolean heatRisk) { }

    /** 시작, 매시간, 냉매 효과 종료, 귀가 시점을 포함해 구간 경계의 극값도 보존한다. */
    public Curve calculate(Conditions input, double ambientC, int minutes) {
        if (minutes < 0 || minutes > 60 * 24 * 31 || !Double.isFinite(ambientC)) {
            throw new IllegalArgumentException("모의 기간은 최대 31일이며 유효한 외기온이 필요합니다.");
        }
        List<Sample> samples = new ArrayList<>();
        double temperature = input.initialC();
        double min = temperature;
        double max = temperature;
        int elapsed = 0;
        samples.add(new Sample(0, temperature));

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
            samples.add(new Sample(next, temperature));
            elapsed = next;
        }
        return new Curve(List.copyOf(samples), min, max, min <= 0, min < input.lowerC(), max > input.upperC());
    }

    /** 뉴턴 냉각 모델로 일정한 주변 온도에 가까워지는 과정을 근사한다. */
    private double approach(double current, double target, int minutes, int halfMinutes) {
        double remaining = Math.pow(0.5, (double) minutes / halfMinutes);
        return current * remaining + target * (1 - remaining);
    }
}
