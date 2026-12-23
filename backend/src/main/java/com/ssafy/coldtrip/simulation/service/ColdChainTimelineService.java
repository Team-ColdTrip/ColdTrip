package com.ssafy.coldtrip.simulation.service;

import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.RouteInfo;
import com.ssafy.coldtrip.simulation.domain.AirportSchedule;
import com.ssafy.coldtrip.simulation.domain.Itinerary;
import com.ssafy.coldtrip.simulation.domain.Location;
import com.ssafy.coldtrip.simulation.domain.Stop;
import com.ssafy.coldtrip.simulation.domain.Timeline;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ColdChainTimelineService {

    private final ExternalDataPort externalData;

    /** 구간별 이동 시간을 조회할 외부 데이터 제공자를 주입받는다. */
    public ColdChainTimelineService(ExternalDataPort externalData) {
        this.externalData = externalData;
    }

    /** 출발지에서 출발한 현지 시각에 각 구간의 이동 시간과 경유지 체류 시간을 더해 공항 도착 시각을 계산한다. */
    public Timeline calculate(LocalDateTime departureAt, AirportSchedule schedule, Itinerary itinerary) {
        List<LocalDateTime> departures = new ArrayList<>();
        Location from = itinerary.start();
        LocalDateTime time = departureAt;
        boolean degradedMode = false;

        for (Stop stop : itinerary.stops()) {
            RouteInfo route = routeBetween(from, stop.location());
            time = time.plusMinutes(route.durationMinutes()).plusMinutes(stop.stayMinutes());
            degradedMode |= route.degradedMode();
            departures.add(time);
            from = stop.location();
        }

        RouteInfo lastRoute = routeBetween(from, itinerary.airport());
        LocalDateTime arrival = time.plusMinutes(lastRoute.durationMinutes());
        return new Timeline(arrival, schedule, degradedMode || lastRoute.degradedMode(), List.copyOf(departures));
    }

    /** 두 지점 사이의 이동 시간을 조회하고 음수이면 예외를 던진다. */
    private RouteInfo routeBetween(Location from, Location to) {
        RouteInfo route = externalData.getRouteTime(from.latitude(), from.longitude(), to.latitude(), to.longitude());
        if (route.durationMinutes() < 0) {
            throw new IllegalStateException("이동 시간은 음수일 수 없습니다.");
        }
        return route;
    }
}
