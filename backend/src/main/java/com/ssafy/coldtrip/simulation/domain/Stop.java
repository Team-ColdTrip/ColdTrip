package com.ssafy.coldtrip.simulation.domain;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Objects;

/** 경유지 위치와 체류 시간, 계획에서 연결된 장소 번호를 함께 보관한다. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Stop(Location location, int stayMinutes, Long placeId) {
    public Stop(Location location, int stayMinutes) {
        this(location, stayMinutes, null);
    }

    /** 경유지 위치가 있고 체류 시간과 장소 번호가 유효한지 확인한다. */
    public Stop {
        Objects.requireNonNull(location);
        if (stayMinutes < 0) {
            throw new IllegalArgumentException("체류 시간은 음수일 수 없습니다.");
        }
        if (placeId != null && placeId <= 0) {
            throw new IllegalArgumentException("장소 번호는 양수여야 합니다.");
        }
    }
}
