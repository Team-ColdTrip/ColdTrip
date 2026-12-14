package com.ssafy.coldtrip.simulation.domain;

import java.util.List;
import java.util.Objects;

public record Itinerary(Location start, List<Stop> stops, Location airport) {
    /** 출발지와 공항을 확인하고 경유지 목록을 변경할 수 없도록 복사한다. */
    public Itinerary {
        Objects.requireNonNull(start);
        stops = List.copyOf(stops);
        Objects.requireNonNull(airport);
    }
}
