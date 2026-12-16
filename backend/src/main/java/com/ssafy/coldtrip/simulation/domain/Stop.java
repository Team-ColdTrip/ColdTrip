package com.ssafy.coldtrip.simulation.domain;

import java.util.Objects;

public record Stop(Location location, int stayMinutes) {
    /** 경유지 위치가 있고 체류 시간이 0분 이상인지 확인한다. */
    public Stop {
        Objects.requireNonNull(location);
        if (stayMinutes < 0) {
            throw new IllegalArgumentException("체류 시간은 음수일 수 없습니다.");
        }
    }
}
