package com.ssafy.coldtrip.external.adapter;

import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * OSRM 경로 API를 통해 두 좌표 간 이동 소요시간(분)을 조회합니다.
 */
@Component
public class OsrmRouteClient {

    private final RestClient restClient;

    @Autowired
    public OsrmRouteClient(
            RestClient.Builder builder,
            @Value("${coldtrip.external.route-base-url:https://router.project-osrm.org}") String baseUrl,
            @Value("${coldtrip.external.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${coldtrip.external.read-timeout-ms:3000}") int readTimeoutMs) {
        this(ExternalRestClients.build(builder, baseUrl, connectTimeoutMs, readTimeoutMs));
    }

    OsrmRouteClient(RestClient restClient) {
        this.restClient = restClient;
    }

    /**
     * 출발지/도착지 좌표 간 이동 소요시간을 분 단위(올림)로 반환합니다.
     */
    public int fetchRouteMinutes(double startLat, double startLng, double endLat, double endLng) {
        validateCoordinate(startLat, startLng);
        validateCoordinate(endLat, endLng);
        if (Double.compare(startLat, endLat) == 0 && Double.compare(startLng, endLng) == 0) {
            return 0;
        }

        // OSRM은 "경도,위도;경도,위도" 순서를 사용하며, 쉼표와 세미콜론이 인코딩되지 않아야 한다.
        String path = String.format(
                Locale.ROOT, "/route/v1/driving/%s,%s;%s,%s?overview=false", startLng, startLat, endLng, endLat);
        OsrmResponse response = restClient.get()
                .uri(path)
                .retrieve()
                .body(OsrmResponse.class);

        if (response == null || response.routes() == null || response.routes().isEmpty()
                || response.routes().getFirst() == null) {
            throw new IllegalStateException("OSRM 응답에 경로 정보가 없습니다.");
        }
        Double durationSeconds = response.routes().getFirst().duration();
        if (durationSeconds == null || !Double.isFinite(durationSeconds) || durationSeconds < 0) {
            throw new IllegalStateException("OSRM 소요시간 값이 유효하지 않습니다.");
        }
        return (int) Math.ceil(durationSeconds / 60.0);
    }

    static void validateCoordinate(double lat, double lng) {
        if (!Double.isFinite(lat) || lat < -90.0 || lat > 90.0
                || !Double.isFinite(lng) || lng < -180.0 || lng > 180.0) {
            throw new IllegalArgumentException("유효하지 않은 위경도 좌표입니다.");
        }
    }

    record OsrmResponse(List<Route> routes) {
        record Route(Double duration) {
        }
    }
}
