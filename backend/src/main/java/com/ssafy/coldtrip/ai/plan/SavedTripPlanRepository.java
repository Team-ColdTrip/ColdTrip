package com.ssafy.coldtrip.ai.plan;

import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.trip.StoredTripInput;
import com.ssafy.coldtrip.trip.TripMapper;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

/**
 * 회원이 저장한 일정을 AI 브리핑의 계획으로 제공한다.
 * 저장된 계획이 없으면 시연용 fixture를 같은 조회 계약으로 제공한다.
 */
@Repository
@Primary
public class SavedTripPlanRepository implements TripPlanRepository {
    private final TripMapper tripMapper;
    private final ObjectMapper json;
    private final FixtureTripPlanRepository fixtures;

    public SavedTripPlanRepository(TripMapper tripMapper, ObjectMapper json,
                                   FixtureTripPlanRepository fixtures) {
        this.tripMapper = tripMapper;
        this.json = json;
        this.fixtures = fixtures;
    }

    @Override
    public TripPlanSnapshot findOwned(long planId, long ownerId) {
        var saved = tripMapper.find(ownerId, planId);
        if (saved != null) {
            SimulationRequest request = StoredTripInput.read(json, saved.inputJson()).request();
            return new TripPlanSnapshot(saved.id(), ownerId, saved.version(), saved.title(), request,
                    TripPlanSnapshot.InputType.PLAN);
        }
        return fixtures.findOwned(planId, ownerId);
    }
}
