package com.ssafy.coldtrip.ai.plan;

import java.util.HashMap;
import java.util.Map;

/** W05 저장 API가 생기기 전까지 실제 Java 시뮬레이션을 연결하는 읽기 전용 고정 계획이다. */
public final class FixtureTripPlanRepository implements TripPlanRepository {

    private final Map<Long, TripPlanSnapshot> plans;

    public FixtureTripPlanRepository(TripPlanSnapshot... fixtures) {
        var byId = new HashMap<Long, TripPlanSnapshot>();
        for (TripPlanSnapshot fixture : fixtures) {
            byId.put(fixture.planId(), fixture);
        }
        plans = Map.copyOf(byId);
    }

    @Override
    public TripPlanSnapshot findOwned(long planId, long ownerId) {
        TripPlanSnapshot plan = plans.get(planId);
        return plan != null && plan.ownerId() == ownerId ? plan : null;
    }
}
