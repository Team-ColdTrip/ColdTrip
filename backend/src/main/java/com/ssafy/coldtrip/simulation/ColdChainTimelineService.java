package com.ssafy.coldtrip.simulation;

import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.RouteInfo;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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

    public record Location(double latitude, double longitude) {
        /** 위도와 경도가 유효한 범위인지 확인한다. */
        public Location {
            if (!(latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180)) {
                throw new IllegalArgumentException("위도 또는 경도 범위를 확인하세요.");
            }
        }
    }

    public record Stop(Location location, int stayMinutes) {
        /** 경유지 위치가 있고 체류 시간이 0분 이상인지 확인한다. */
        public Stop {
            Objects.requireNonNull(location);
            if (stayMinutes < 0) {
                throw new IllegalArgumentException("체류 시간은 음수일 수 없습니다.");
            }
        }
    }

    public record Itinerary(Location start, List<Stop> stops, Location airport) {
        /** 출발지와 공항을 확인하고 경유지 목록을 변경할 수 없도록 복사한다. */
        public Itinerary {
            Objects.requireNonNull(start);
            stops = List.copyOf(stops);
            Objects.requireNonNull(airport);
        }
    }

    public enum AirportRisk {
        DANGER, CAUTION, SAFE
    }

    // 항공편별 안내 시각을 사용한다. 공항에서 수속을 완료해야 하는 여정에 적용한다.
    public record AirportSchedule(LocalDateTime recommendedArrival, LocalDateTime checkInDeadline) {
        /** 권장 도착 시각이 수속 마감 시각보다 이른지 확인한다. */
        public AirportSchedule {
            if (!recommendedArrival.isBefore(checkInDeadline)) {
                throw new IllegalArgumentException("권장 도착 시각은 수속 마감보다 빨라야 합니다.");
            }
        }
    }

    /** 공항 도착 예상 결과다. 한 구간이라도 대체 이동 시간을 사용하면 {@code degradedMode}가 참이다. */
    public record Timeline(LocalDateTime arrivalAt, AirportSchedule schedule, boolean degradedMode,
                           List<LocalDateTime> stopDepartures) {
        /** 공항 도착부터 수속 마감까지 대기와 수속에 쓸 수 있는 시간을 반환한다. 마감을 넘기면 음수다. */
        public Duration margin() {
            return Duration.between(arrivalAt, schedule.checkInDeadline());
        }

        /** 권장 도착 시각까지는 안전, 이후 수속 마감 전까지는 주의, 마감 시각부터는 위험으로 판정한다. */
        public AirportRisk airportRisk() {
            if (!arrivalAt.isBefore(schedule.checkInDeadline())) {
                return AirportRisk.DANGER;
            }
            if (arrivalAt.isAfter(schedule.recommendedArrival())) {
                return AirportRisk.CAUTION;
            }
            return AirportRisk.SAFE;
        }
    }
}
