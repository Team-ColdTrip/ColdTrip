package com.ssafy.coldtrip.ai.tool;

/** 같은 도시의 실내 장소 후보이며 placeId는 spot 테이블의 실제 번호다. */
public record SpotCandidate(long placeId, String title, double latitude, double longitude) {
}
