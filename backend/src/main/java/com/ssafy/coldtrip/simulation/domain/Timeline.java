package com.ssafy.coldtrip.simulation.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/** 공항 도착 예상 결과다. 한 구간이라도 대체 이동 시간을 사용하면 {@code degradedMode}가 참이다. */
public record Timeline(LocalDateTime arrivalAt, AirportSchedule schedule, boolean degradedMode,
                       List<LocalDateTime> stopDepartures) {
    /** 공항 도착부터 수속 마감까지 대기와 수속에 쓸 수 있는 시간을 반환한다. 마감을 넘기면 음수다. */
    public Duration margin() {
        if (schedule == null) return Duration.ZERO;
        return Duration.between(arrivalAt, schedule.checkInDeadline());
    }

    /** 권장 도착 시각까지는 안전, 이후 수속 마감 전까지는 주의, 마감 시각부터는 위험으로 판정한다. */
    public AirportRisk airportRisk() {
        if (schedule == null) return null;
        if (!arrivalAt.isBefore(schedule.checkInDeadline())) {
            return AirportRisk.DANGER;
        }
        if (arrivalAt.isAfter(schedule.recommendedArrival())) {
            return AirportRisk.CAUTION;
        }
        return AirportRisk.SAFE;
    }
}
