package com.ssafy.coldtrip.simulation.domain;

import java.time.LocalDateTime;

// 항공편별 안내 시각을 사용한다. 공항에서 수속을 완료해야 하는 여정에 적용한다.
public record AirportSchedule(LocalDateTime recommendedArrival, LocalDateTime checkInDeadline) {
    /** 권장 도착 시각이 수속 마감 시각보다 이른지 확인한다. */
    public AirportSchedule {
        if (!recommendedArrival.isBefore(checkInDeadline)) {
            throw new IllegalArgumentException("권장 도착 시각은 수속 마감보다 빨라야 합니다.");
        }
    }
}
