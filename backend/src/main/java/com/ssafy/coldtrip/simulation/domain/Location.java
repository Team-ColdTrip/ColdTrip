package com.ssafy.coldtrip.simulation.domain;

public record Location(double latitude, double longitude) {
    /** 위도와 경도가 유효한 범위인지 확인한다. */
    public Location {
        if (!(latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180)) {
            throw new IllegalArgumentException("위도 또는 경도 범위를 확인하세요.");
        }
    }
}
