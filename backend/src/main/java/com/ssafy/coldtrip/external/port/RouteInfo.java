package com.ssafy.coldtrip.external.port;

/**
 * 동선의 한 이동 구간에 대한 소요시간을 시뮬레이터에 전달하는 DTO입니다.
 * 시뮬레이터는 이 값을 도착 예정 시각과 공항 마감 충족 여부를 계산하는 데 사용합니다.
 * 예를 들어 경로 제공자가 61초를 반환하면 분 단위로 올림해 2분을 전달합니다.
 *
 * @param durationMinutes 분 단위 이동 소요시간
 * @param degradedMode 거리 기반 추정 등의 대체값이면 {@code true}, 정상 조회값 또는 정상 캐시값이면 {@code false}
 */
public record RouteInfo(int durationMinutes, boolean degradedMode) {
}
