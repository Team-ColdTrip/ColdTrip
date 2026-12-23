package com.ssafy.coldtrip.external.adapter;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Open-Meteo API를 통해 도시별 현지 날짜의 일 최고 예보 기온을 조회합니다.
 */
@Component
public class OpenMeteoWeatherClient {

    private static final Map<String, CityCoordinate> CITY_COORDINATES = Map.of(
            "BUSAN", new CityCoordinate(35.1796, 129.0756, "Asia/Seoul"),
            "FUKUOKA", new CityCoordinate(33.5902, 130.4017, "Asia/Tokyo"),
            "TOKYO", new CityCoordinate(35.6762, 139.6503, "Asia/Tokyo"),
            "OSAKA", new CityCoordinate(34.6937, 135.5023, "Asia/Tokyo"),
            "BANGKOK", new CityCoordinate(13.7563, 100.5018, "Asia/Bangkok"),
            "PARIS", new CityCoordinate(48.8566, 2.3522, "Europe/Paris")
    );

    private final RestClient restClient;

    @Autowired
    public OpenMeteoWeatherClient(
            RestClient.Builder builder,
            @Value("${coldtrip.external.weather-base-url:https://api.open-meteo.com}") String baseUrl,
            @Value("${coldtrip.external.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${coldtrip.external.read-timeout-ms:3000}") int readTimeoutMs) {
        this(ExternalRestClients.build(builder, baseUrl, connectTimeoutMs, readTimeoutMs));
    }

    OpenMeteoWeatherClient(RestClient restClient) {
        this.restClient = restClient;
    }

    /**
     * 지정한 도시와 날짜의 일 최고 예보 기온(℃)을 조회합니다.
     */
    public double fetchDailyMaxTemp(String cityCode, LocalDate date) {
        if (cityCode == null || cityCode.isBlank() || date == null) {
            throw new IllegalArgumentException("도시 코드와 날짜는 필수입니다.");
        }
        CityCoordinate coord = CITY_COORDINATES.get(cityCode.trim().toUpperCase(Locale.ROOT));
        if (coord == null) {
            throw new IllegalArgumentException("지원하지 않는 도시 코드입니다: " + cityCode);
        }

        OpenMeteoResponse response = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/v1/forecast")
                        .queryParam("latitude", coord.lat())
                        .queryParam("longitude", coord.lng())
                        .queryParam("daily", "temperature_2m_max")
                        .queryParam("timezone", coord.timezone())
                        .queryParam("start_date", date.toString())
                        .queryParam("end_date", date.toString())
                        .build())
                .retrieve()
                .body(OpenMeteoResponse.class);

        if (response == null || response.daily() == null || response.daily().temperature2mMax() == null
                || response.daily().temperature2mMax().isEmpty()) {
            throw new IllegalStateException("Open-Meteo 응답에 기온 정보가 없습니다.");
        }
        Double temp = response.daily().temperature2mMax().get(0);
        if (temp == null || !Double.isFinite(temp)) {
            throw new IllegalStateException("Open-Meteo 기온 값이 유효하지 않습니다.");
        }
        return temp;
    }

    private record CityCoordinate(double lat, double lng, String timezone) {
    }

    record OpenMeteoResponse(Daily daily) {
        record Daily(
                @JsonProperty("temperature_2m_max")
                List<Double> temperature2mMax) {
        }
    }
}
