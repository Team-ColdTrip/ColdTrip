package com.ssafy.coldtrip.external.port;

import java.time.LocalDate;

/**
 * 시뮬레이터가 경로 소요시간, 기온, 환율을 조회할 때 사용하는 내부 인터페이스입니다.
 * 외부 API 호출, Redis 캐시 조회, 장애 시 대체값 선택은 이 인터페이스의 구현체가 담당합니다.
 * 시뮬레이터는 반환 DTO의 {@code degradedMode}를 통해 대체값 사용 여부를 확인할 수 있습니다.
 * 테스트에서는 고정값을 반환하는 구현체를 주입해 외부 서비스 없이 시뮬레이터를 검증할 수 있습니다.
 */
public interface ExternalDataPort {

    /**
     * 출발지에서 도착지까지의 이동 소요시간을 조회합니다.
     *
     * @param startLat 출발지 위도(십진 도)
     * @param startLng 출발지 경도(십진 도)
     * @param endLat 도착지 위도(십진 도)
     * @param endLng 도착지 경도(십진 도)
     * @return 분 단위 소요시간과 대체값 사용 여부
     */
    RouteInfo getRouteTime(double startLat, double startLng, double endLat, double endLng);

    /**
     * 해당 도시의 현지 날짜를 기준으로 일 최고 예보 기온을 조회합니다.
     * 같은 도시와 날짜를 사용하는 수령 시나리오에는 이 값을 공통으로 적용할 수 있습니다.
     *
     * @param cityCode 도시 코드(예: {@code BUSAN}, {@code FUKUOKA})
     * @param date 해당 도시의 현지 날짜
     * @return 섭씨 기온과 대체값 사용 여부
     */
    WeatherInfo getForecastTemp(String cityCode, LocalDate date);

    /**
     * 일본 엔화를 미국 달러로 환산하는 데 사용할 환율을 조회합니다.
     *
     * @return 1엔당 미국 달러 금액과 대체값 사용 여부
     */
    ExchangeRateInfo getJpyToUsdRate();
}
