package com.ssafy.coldtrip.ai.plan;

/** W05 계획 저장소와 AI 브리핑 사이의 읽기 계약이다. */
public interface TripPlanRepository {

    /** 회원이 소유한 계획만 반환한다. 없거나 다른 회원의 계획이면 null이다. */
    TripPlanSnapshot findOwned(long planId, long ownerId);
}
