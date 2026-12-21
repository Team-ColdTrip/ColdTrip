package com.ssafy.coldtrip.external.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@DisplayName("외부 API 클라이언트 요청 및 응답 파싱")
class ExternalApiClientsTest {

    @Test
    @DisplayName("Open-Meteo에서 도시·날짜 기준 일 최고 기온을 조회한다")
    void fetchDailyMaxTemp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.open-meteo.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.open-meteo.com/v1/forecast"
                        + "?latitude=35.1796&longitude=129.0756"
                        + "&daily=temperature_2m_max&timezone=Asia/Seoul"
                        + "&start_date=2026-12-18&end_date=2026-12-18"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"daily\":{\"temperature_2m_max\":[12.4]}}", MediaType.APPLICATION_JSON));

        var client = new OpenMeteoWeatherClient(builder.build());
        double temp = client.fetchDailyMaxTemp("busan", LocalDate.of(2026, 12, 18));

        assertThat(temp).isEqualTo(12.4);
        server.verify();
    }

    @Test
    @DisplayName("Open-Meteo 미지원 도시 코드나 빈 응답은 예외가 발생한다")
    void rejectUnsupportedCityOrEmptyWeather() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.open-meteo.com");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.open-meteo.com/v1/forecast"
                        + "?latitude=35.6762&longitude=139.6503"
                        + "&daily=temperature_2m_max&timezone=Asia/Tokyo"
                        + "&start_date=2026-12-18&end_date=2026-12-18"))
                .andRespond(withSuccess("{\"daily\":{\"temperature_2m_max\":[]}}", MediaType.APPLICATION_JSON));

        var client = new OpenMeteoWeatherClient(builder.build());

        assertThatThrownBy(() -> client.fetchDailyMaxTemp("SEOUL", LocalDate.of(2026, 12, 18)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.fetchDailyMaxTemp("TOKYO", LocalDate.of(2026, 12, 18)))
                .isInstanceOf(IllegalStateException.class);
        server.verify();
    }

    @Test
    @DisplayName("Frankfurter 환율 145엔/달러를 소수 8자리 HALF_UP 역수로 변환한다")
    void fetchJpyToUsdRate() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.frankfurter.app");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.frankfurter.app/latest?from=USD&to=JPY"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"rates\":{\"JPY\":145}}", MediaType.APPLICATION_JSON));

        var client = new FrankfurterExchangeClient(builder.build());
        BigDecimal rate = client.fetchJpyToUsdRate();

        assertThat(rate).isEqualByComparingTo("0.00689655");
        server.verify();
    }

    @Test
    @DisplayName("OSRM 경로 소요시간 61초를 2분으로 올림해 반환한다")
    void fetchRouteMinutesRoundsUpSeconds() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://router.project-osrm.org");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://router.project-osrm.org/route/v1/driving/129.0,35.1;129.1,35.2?overview=false"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"routes\":[{\"duration\":61.0}]}", MediaType.APPLICATION_JSON));

        var client = new OsrmRouteClient(builder.build());
        int minutes = client.fetchRouteMinutes(35.1, 129.0, 35.2, 129.1);

        assertThat(minutes).isEqualTo(2);
        assertThat(client.fetchRouteMinutes(35.1, 129.0, 35.1, 129.0)).isZero();
        assertThatThrownBy(() -> client.fetchRouteMinutes(95.0, 129.0, 35.2, 129.1))
                .isInstanceOf(IllegalArgumentException.class);
        server.verify();
    }

    @Test
    void rejectRouteResponseWithMissingDuration() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://router.project-osrm.org");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://router.project-osrm.org/route/v1/driving/129.0,35.1;129.1,35.2?overview=false"))
                .andRespond(withSuccess("{\"routes\":[{}]}", MediaType.APPLICATION_JSON));

        var client = new OsrmRouteClient(builder.build());
        assertThatThrownBy(() -> client.fetchRouteMinutes(35.1, 129.0, 35.2, 129.1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("소요시간");
        server.verify();
    }
}
