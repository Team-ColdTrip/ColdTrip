package com.ssafy.coldtrip.ai.plan;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.ssafy.coldtrip.simulation.domain.AirportSchedule;
import com.ssafy.coldtrip.simulation.domain.City;
import com.ssafy.coldtrip.simulation.domain.Itinerary;
import com.ssafy.coldtrip.simulation.domain.Location;
import com.ssafy.coldtrip.simulation.domain.Purchases;
import com.ssafy.coldtrip.simulation.domain.SimulationRoute;
import com.ssafy.coldtrip.simulation.domain.Stop;
import com.ssafy.coldtrip.simulation.domain.TemperatureConditions;
import com.ssafy.coldtrip.simulation.domain.TravelMode;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FixtureTripPlanConfiguration {

    /** 실제 계획 저장소가 추가되면 같은 타입의 빈으로 이 개발용 fixture를 대체한다. */
    @Bean
    @ConditionalOnMissingBean(TripPlanRepository.class)
    public TripPlanRepository fixtureTripPlanRepository(
            @Value("${coldtrip.route-coach.fixture.plan-id:9001}") long planId,
            @Value("${coldtrip.route-coach.fixture.owner-id:1}") long ownerId) {
        return new FixtureTripPlanRepository(busanFixture(planId, ownerId));
    }

    /** 수령지, 해운대 야외 체류, 공항 순서의 결정론적 부산 예시 계획이다. */
    static TripPlanSnapshot busanFixture(long planId, long ownerId) {
        var start = LocalDateTime.of(2026, 12, 18, 10, 0);
        var schedule = new AirportSchedule(start.plusHours(1), start.plusHours(2));
        var itinerary = new Itinerary(
                new Location(35.1578, 129.0596),
                List.of(new Stop(new Location(35.1578, 129.0596), 10, 4L),
                        new Stop(new Location(35.1587, 129.1604), 70, 6L)),
                new Location(35.1710, 128.9460));
        var request = new SimulationRequest(
                City.BUSAN, TravelMode.PICKUP_RETURN, start, schedule, start.plusHours(3), 60, 0,
                new TemperatureConditions(5, 2, 8, 5, 240, 60),
                new Purchases(BigDecimal.ZERO, BigDecimal.ZERO),
                new SimulationRoute(itinerary, 0), null);
        return new TripPlanSnapshot(planId, ownerId, 0, "부산 야외 일정 예시", request,
                TripPlanSnapshot.InputType.FIXTURE);
    }
}
