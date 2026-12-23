package com.ssafy.coldtrip.simulation.service;

import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;

/** 웹이나 다른 기능에서 여행 시뮬레이션을 실행할 때 사용하는 계약이다. */
public interface SimulateTrip {

    /** 현재 동선의 판정과 선택적으로 입력한 기존 동선의 판정을 반환한다. */
    SimulationResponse simulate(SimulationRequest request);
}
