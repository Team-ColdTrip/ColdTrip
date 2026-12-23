package com.ssafy.coldtrip.simulation.domain;

/** 리포트에서 실제 계산에 반영하는 연착·폭염·보안 대기 조건이다. */
public record ScenarioModifiers(int flightDelayHours, double heatwaveDeltaC, int securityDelayMinutes) {
    public ScenarioModifiers {
        if (flightDelayHours < 0 || flightDelayHours > 24
                || !Double.isFinite(heatwaveDeltaC) || heatwaveDeltaC < 0 || heatwaveDeltaC > 20
                || securityDelayMinutes < 0 || securityDelayMinutes > 240) {
            throw new IllegalArgumentException("연착·폭염·보안 대기 조건을 확인하세요.");
        }
    }

    public static ScenarioModifiers none() {
        return new ScenarioModifiers(0, 0, 0);
    }
}
