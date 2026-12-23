package com.ssafy.coldtrip.simulation.domain;

/** pickupIndex는 0부터 시작하는 수령 경유지 번호다. 지참이면 생략한다. */
public record SimulationRoute(Itinerary itinerary, Integer pickupIndex) { }
