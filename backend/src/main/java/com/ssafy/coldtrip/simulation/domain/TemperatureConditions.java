package com.ssafy.coldtrip.simulation.domain;

/** 제품 표시 범위와 장비의 가정값. halfMinutes는 주변과의 온도 차가 절반이 되는 시간이다. */
public record TemperatureConditions(double initialC, double lowerC, double upperC,
                         double packC, int packMinutes, int halfMinutes) {
    public TemperatureConditions {
        if (!Double.isFinite(initialC) || !Double.isFinite(lowerC) || !Double.isFinite(upperC)
                || !Double.isFinite(packC) || lowerC >= upperC || packMinutes < 0 || halfMinutes <= 0) {
            throw new IllegalArgumentException("보관 범위와 장비 조건을 확인하세요.");
        }
    }
}
