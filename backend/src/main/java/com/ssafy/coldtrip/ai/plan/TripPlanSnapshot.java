package com.ssafy.coldtrip.ai.plan;

import com.ssafy.coldtrip.simulation.dto.SimulationRequest;

/** 브리핑에 필요한 계획의 현재 버전과 계산 조건을 한 묶음으로 전달한다. */
public record TripPlanSnapshot(long planId, long ownerId, int version, String title,
                               SimulationRequest request, InputType inputType) {

    public enum InputType {
        FIXTURE,
        PLAN
    }
}
