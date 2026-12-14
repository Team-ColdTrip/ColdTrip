package com.ssafy.coldtrip.simulation;

import com.ssafy.coldtrip.simulation.ColdChainTimelineService.AirportSchedule;
import com.ssafy.coldtrip.simulation.ColdChainTimelineService.Itinerary;
import com.ssafy.coldtrip.simulation.CustomsService.City;
import com.ssafy.coldtrip.simulation.CustomsService.Purchases;
import com.ssafy.coldtrip.simulation.TemperatureService.Conditions;
import java.time.LocalDateTime;

/** 시각은 출발 도시 현지 기준이다. 비행과 귀가 구간은 시차를 피하기 위해 분으로 받는다. */
public record SimulationRequest(City cityCode, Mode mode, LocalDateTime departureAt,
                                AirportSchedule schedule, LocalDateTime flightAt, int flightToHomeMinutes,
                                int carriedMinutes, Conditions conditions, Purchases purchases,
                                Route route, Route before) {

    public enum Mode {
        BRING_RETURN, PICKUP_RETURN
    }

    /** pickupIndex는 0부터 시작하는 수령 경유지 번호다. 지참이면 생략한다. */
    public record Route(Itinerary itinerary, Integer pickupIndex) { }

    /** 필수값과 시각 순서를 확인한 뒤 외부 데이터를 조회한다. */
    public SimulationRequest {
        if (cityCode == null || mode == null || departureAt == null || schedule == null || flightAt == null
                || conditions == null || purchases == null || route == null
                || !departureAt.isBefore(flightAt) || !schedule.checkInDeadline().isBefore(flightAt)
                || flightToHomeMinutes <= 0 || carriedMinutes < 0
                || (mode == Mode.PICKUP_RETURN && carriedMinutes != 0)) {
            throw new IllegalArgumentException("여정의 필수값과 항공편 시각을 확인하세요.");
        }
        validateRoute(route, mode);
        if (before != null) {
            validateRoute(before, mode);
        }
    }

    /** 비교할 동선마다 수령지 순서가 다를 수 있으므로 각각 확인한다. */
    private static void validateRoute(Route route, Mode mode) {
        Integer index = route.pickupIndex();
        if (route.itinerary() == null || route.itinerary().stops().size() > 50
                || (mode == Mode.BRING_RETURN && index != null)
                || (mode == Mode.PICKUP_RETURN
                && (index == null || index < 0 || index >= route.itinerary().stops().size()))) {
            throw new IllegalArgumentException("경유지는 최대 50개이며 현지 수령 시 수령지를 지정해야 합니다.");
        }
    }
}
