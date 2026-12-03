package com.ssafy.coldtrip.external.port;

/**
 * 요청한 도시와 날짜의 예보 기온을 시뮬레이터에 전달하는 DTO입니다.
 * 시뮬레이터는 현지 날짜의 일 최고 예보 기온을 보냉 부담을 계산하는 입력값으로 사용합니다.
 *
 * @param temperatureCelsius 해당 도시의 현지 날짜 기준 일 최고 예보 기온(℃) 또는 대체 기온
 * @param degradedMode 기본 기온 등의 대체값이면 {@code true}, 정상 조회값 또는 정상 캐시값이면 {@code false}
 */
public record WeatherInfo(double temperatureCelsius, boolean degradedMode) {
}
