package com.ssafy.coldtrip.simulation.dto;

import com.ssafy.coldtrip.simulation.domain.AirportSchedule;
import com.ssafy.coldtrip.simulation.domain.City;
import com.ssafy.coldtrip.simulation.domain.Purchases;
import com.ssafy.coldtrip.simulation.domain.SimulationRoute;
import com.ssafy.coldtrip.simulation.domain.TemperatureConditions;
import com.ssafy.coldtrip.simulation.domain.TravelMode;
import com.ssafy.coldtrip.simulation.domain.ScenarioModifiers;
import java.time.LocalDateTime;

/** 시각은 출발 도시 현지 기준이다. 비행과 귀가 구간은 시차를 피하기 위해 분으로 받는다. */
public record SimulationRequest(City cityCode, TravelMode mode, LocalDateTime departureAt,
                                AirportSchedule schedule, LocalDateTime flightAt, int flightToHomeMinutes,
                                int carriedMinutes, TemperatureConditions conditions, Purchases purchases,
                                SimulationRoute route, SimulationRoute before, ScenarioModifiers modifiers) {

    public SimulationRequest(City cityCode, TravelMode mode, LocalDateTime departureAt,
                             AirportSchedule schedule, LocalDateTime flightAt, int flightToHomeMinutes,
                             int carriedMinutes, TemperatureConditions conditions, Purchases purchases,
                             SimulationRoute route, SimulationRoute before) {
        this(cityCode, mode, departureAt, schedule, flightAt, flightToHomeMinutes, carriedMinutes,
                conditions, purchases, route, before, ScenarioModifiers.none());
    }

    @Override
    public ScenarioModifiers modifiers() {
        return modifiers == null ? ScenarioModifiers.none() : modifiers;
    }

    /** 필수값과 시각 순서를 확인한 뒤 외부 데이터를 조회한다. */
    public SimulationRequest {
        // 기존 저장본은 세 항공 필드를 모두 갖는다. 일반 동선은 세 필드를 함께 비운다.
        boolean ground = schedule == null && flightAt == null && flightToHomeMinutes == 0;
        boolean validFlight = schedule != null && flightAt != null && departureAt != null
                && departureAt.isBefore(flightAt) && schedule.checkInDeadline().isBefore(flightAt)
                && flightToHomeMinutes > 0;
        if (cityCode == null || mode == null || departureAt == null || (!ground && !validFlight)
                || conditions == null || purchases == null || route == null
                || carriedMinutes < 0
                || (mode == TravelMode.PICKUP_RETURN && carriedMinutes != 0)) {
            throw new IllegalArgumentException("여정의 필수값과 항공편 시각을 확인하세요.");
        }
        validateRoute(route, mode);
        if (before != null) {
            validateRoute(before, mode);
        }
    }

    /** 비교할 동선마다 수령지 순서가 다를 수 있으므로 각각 확인한다. */
    private static void validateRoute(SimulationRoute route, TravelMode mode) {
        Integer index = route.pickupIndex();
        if (route.itinerary() == null || route.itinerary().stops().size() > 50
                || (mode == TravelMode.BRING_RETURN && index != null)
                || (mode == TravelMode.PICKUP_RETURN
                && (index == null || index < 0 || index >= route.itinerary().stops().size()))) {
            throw new IllegalArgumentException("경유지는 최대 50개이며 현지 수령 시 수령지를 지정해야 합니다.");
        }
    }
}
