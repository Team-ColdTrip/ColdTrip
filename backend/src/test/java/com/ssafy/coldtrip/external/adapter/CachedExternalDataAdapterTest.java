package com.ssafy.coldtrip.external.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.external.port.ExchangeRateInfo;
import com.ssafy.coldtrip.external.port.ExternalRequestScope;
import com.ssafy.coldtrip.external.port.RouteInfo;
import com.ssafy.coldtrip.external.port.WeatherInfo;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.web.client.RestClientException;

@DisplayName("Redis 차등 TTL 캐싱 및 외부 API 장애 폴백")
class CachedExternalDataAdapterTest {

    private StringRedisTemplate redis;
    private ValueOperations<String, String> valueOps;
    private OsrmRouteClient routeClient;
    private OpenMeteoWeatherClient weatherClient;
    private FrankfurterExchangeClient exchangeClient;
    private CachedExternalDataAdapter adapter;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(valueOps);
        routeClient = mock(OsrmRouteClient.class);
        weatherClient = mock(OpenMeteoWeatherClient.class);
        exchangeClient = mock(FrankfurterExchangeClient.class);
        adapter = new CachedExternalDataAdapter(
                redis, routeClient, weatherClient, exchangeClient, new StubExternalDataAdapter());
    }

    @Test
    @DisplayName("캐시 적중 시 외부 API를 호출하지 않고 정상 모드 값을 반환한다")
    void returnCachedValuesWithoutRemoteCall() {
        LocalDate date = LocalDate.of(2026, 12, 18);
        when(valueOps.get("coldtrip:weather:BUSAN:2026-12-18")).thenReturn("14.5");
        when(valueOps.get("coldtrip:exchange:JPY:USD")).thenReturn("0.00670000");
        when(valueOps.get("coldtrip:route:35.10000:129.00000:35.20000:129.10000")).thenReturn("18");

        WeatherInfo weather = adapter.getForecastTemp("busan", date);
        ExchangeRateInfo rate = adapter.getJpyToUsdRate();
        RouteInfo route = adapter.getRouteTime(35.1, 129.0, 35.2, 129.1);

        assertThat(weather).isEqualTo(new WeatherInfo(14.5, false));
        assertThat(rate.usdPerJpy()).isEqualByComparingTo("0.00670000");
        assertThat(rate.degradedMode()).isFalse();
        assertThat(route).isEqualTo(new RouteInfo(18, false));
        verifyNoInteractions(weatherClient, exchangeClient, routeClient);
    }

    @Test
    @DisplayName("캐시 미스 시 기온 1시간·환율 3시간·경로 24시간 TTL로 Redis에 저장한다")
    void storeWithDifferentialTtlOnCacheMiss() {
        LocalDate date = LocalDate.of(2026, 12, 18);
        when(weatherClient.fetchDailyMaxTemp("FUKUOKA", date)).thenReturn(11.2);
        when(exchangeClient.fetchJpyToUsdRate()).thenReturn(new BigDecimal("0.00689655"));
        when(routeClient.fetchRouteMinutes(33.59, 130.40, 33.58, 130.42)).thenReturn(15);

        WeatherInfo weather = adapter.getForecastTemp("FUKUOKA", date);
        ExchangeRateInfo rate = adapter.getJpyToUsdRate();
        RouteInfo route = adapter.getRouteTime(33.59, 130.40, 33.58, 130.42);

        assertThat(weather).isEqualTo(new WeatherInfo(11.2, false));
        assertThat(rate).isEqualTo(new ExchangeRateInfo(new BigDecimal("0.00689655"), false));
        assertThat(route).isEqualTo(new RouteInfo(15, false));

        verify(valueOps).set("coldtrip:weather:FUKUOKA:2026-12-18", "11.2", Duration.ofHours(1));
        verify(valueOps).set("coldtrip:exchange:JPY:USD", "0.00689655", Duration.ofHours(3));
        verify(valueOps).set(
                "coldtrip:route:33.59000:130.40000:33.58000:130.42000", "15", Duration.ofHours(24));
    }

    @Test
    @DisplayName("외부 API 장애 시 대체값(degradedMode=true)을 반환하고 Redis에 저장하지 않는다")
    void fallbackWithoutCachingOnExternalFailure() {
        LocalDate date = LocalDate.of(2026, 12, 18);
        when(weatherClient.fetchDailyMaxTemp("TOKYO", date)).thenThrow(new RestClientException("timeout"));
        when(exchangeClient.fetchJpyToUsdRate()).thenThrow(new RestClientException("503"));
        when(routeClient.fetchRouteMinutes(35.68, 139.76, 35.67, 139.77))
                .thenThrow(new RestClientException("502"));

        assertThat(adapter.getForecastTemp("TOKYO", date)).isEqualTo(new WeatherInfo(28.0, true));
        assertThat(adapter.getJpyToUsdRate().degradedMode()).isTrue();
        assertThat(adapter.getRouteTime(35.68, 139.76, 35.67, 139.77)).isEqualTo(new RouteInfo(5, true));

        verify(valueOps, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("Redis 연결 장애나 손상된 캐시 값이 있어도 외부 API 조회와 폴백이 정상 동작한다")
    void tolerateRedisFailureAndCorruptedCache() {
        LocalDate date = LocalDate.of(2026, 12, 18);
        when(valueOps.get("coldtrip:weather:BUSAN:2026-12-18")).thenThrow(new QueryTimeoutException("redis down"));
        when(weatherClient.fetchDailyMaxTemp("BUSAN", date)).thenReturn(9.3);

        when(valueOps.get("coldtrip:exchange:JPY:USD")).thenReturn("not-a-number");
        when(exchangeClient.fetchJpyToUsdRate()).thenThrow(new RestClientException("down"));

        assertThat(adapter.getForecastTemp("BUSAN", date)).isEqualTo(new WeatherInfo(9.3, false));
        assertThat(adapter.getJpyToUsdRate().degradedMode()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"NaN", "Infinity", "-Infinity"})
    void replaceNonFiniteCachedWeather(String cachedValue) {
        LocalDate date = LocalDate.of(2026, 12, 18);
        String key = "coldtrip:weather:BUSAN:2026-12-18";
        when(valueOps.get(key)).thenReturn(cachedValue);
        when(weatherClient.fetchDailyMaxTemp("BUSAN", date)).thenReturn(9.3);

        assertThat(adapter.getForecastTemp("BUSAN", date)).isEqualTo(new WeatherInfo(9.3, false));
        verify(valueOps).set(key, "9.3", Duration.ofHours(1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-0.01"})
    void replaceNonPositiveCachedExchangeRate(String cachedValue) {
        String key = "coldtrip:exchange:JPY:USD";
        when(valueOps.get(key)).thenReturn(cachedValue);
        when(exchangeClient.fetchJpyToUsdRate()).thenReturn(new BigDecimal("0.0067"));

        assertThat(adapter.getJpyToUsdRate()).isEqualTo(new ExchangeRateInfo(new BigDecimal("0.0067"), false));
        verify(valueOps).set(key, "0.0067", Duration.ofHours(3));
    }

    @Test
    void replaceNegativeCachedRoute() {
        String key = "coldtrip:route:35.10000:129.00000:35.20000:129.10000";
        when(valueOps.get(key)).thenReturn("-10");
        when(routeClient.fetchRouteMinutes(35.1, 129.0, 35.2, 129.1)).thenReturn(18);

        assertThat(adapter.getRouteTime(35.1, 129.0, 35.2, 129.1)).isEqualTo(new RouteInfo(18, false));
        verify(valueOps).set(key, "18", Duration.ofHours(24));
    }

    @Test
    void estimateRouteFromDistanceWithoutCachingTheEstimate() {
        when(routeClient.fetchRouteMinutes(35.1, 129.0, 35.11, 129.0))
                .thenThrow(new RestClientException("unavailable"));
        when(routeClient.fetchRouteMinutes(35.1, 129.0, 35.2, 129.0))
                .thenThrow(new RestClientException("unavailable"));

        assertThat(adapter.getRouteTime(35.1, 129.0, 35.11, 129.0)).isEqualTo(new RouteInfo(4, true));
        assertThat(adapter.getRouteTime(35.1, 129.0, 35.2, 129.0)).isEqualTo(new RouteInfo(38, true));
        verify(valueOps, never()).set(anyString(), anyString(), any(Duration.class));
    }

    @Test
    void failedRouteStillAllowsCachedRouteAndNextRequestRetriesImmediately() {
        when(routeClient.fetchRouteMinutes(35.1, 129.0, 35.2, 129.1))
                .thenThrow(new RestClientException("offline"))
                .thenReturn(18);
        when(valueOps.get("coldtrip:route:35.10000:129.00000:35.30000:129.20000")).thenReturn("25");
        ExternalRequestScope.call(() -> {
            assertThat(adapter.getRouteTime(35.1, 129.0, 35.2, 129.1).degradedMode()).isTrue();
            assertThat(adapter.getRouteTime(35.1, 129.0, 35.4, 129.3).degradedMode()).isTrue();
            assertThat(adapter.getRouteTime(35.1, 129.0, 35.3, 129.2)).isEqualTo(new RouteInfo(25, false));
            verify(routeClient, never()).fetchRouteMinutes(35.1, 129.0, 35.4, 129.3);
            verify(valueOps, never()).set(anyString(), anyString(), any(Duration.class));
            return null;
        });
        assertThat(adapter.getRouteTime(35.1, 129.0, 35.2, 129.1)).isEqualTo(new RouteInfo(18, false));
    }

    @Test
    void useZeroForIdenticalCoordinatesWithoutExternalLookup() {
        assertThat(adapter.getRouteTime(35.1, 129.0, 35.1, 129.0)).isEqualTo(new RouteInfo(0, false));
        verifyNoInteractions(valueOps, routeClient);
    }
}
