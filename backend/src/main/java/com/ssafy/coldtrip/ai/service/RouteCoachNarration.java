package com.ssafy.coldtrip.ai.service;

import java.util.List;

/** 모델이 제안한 설명 초안이다. 서비스가 후보·출처·수치 규칙을 다시 검사한다. */
public record RouteCoachNarration(long placeId, List<String> sourceIds, String reason) {
}
