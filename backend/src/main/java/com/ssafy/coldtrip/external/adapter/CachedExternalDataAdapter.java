package com.ssafy.coldtrip.external.adapter;

import com.ssafy.coldtrip.external.port.ExchangeRateInfo;
import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.ExternalRequestScope.Provider;
import com.ssafy.coldtrip.external.port.RouteInfo;
import com.ssafy.coldtrip.external.port.WeatherInfo;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 외부 API 조회 결과에 Redis 차등 TTL 캐시(경로 24시간, 환율 3시간, 기온 1시간)를 적용하고,
 * 외부 API 장애 시 예상 이동 시간 또는 기본 기온·환율을 {@code degradedMode = true}와 함께 반환합니다.
 */
@Primary
@Component
@ConditionalOnProperty(name = "coldtrip.external.enabled", havingValue = "true")
public class CachedExternalDataAdapter implements ExternalDataPort {

    static final Duration ROUTE_TTL = Duration.ofHours(24);
    static final Duration EXCHANGE_TTL = Duration.ofHours(3);
    static final Duration WEATHER_TTL = Duration.ofHours(1);
    static final String EXCHANGE_CACHE_KEY = "coldtrip:exchange:JPY:USD";

    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final double ROAD_DISTANCE_FACTOR = 1.4;
    private static final double FALLBACK_SPEED_KM_PER_HOUR = 25.0;

    private final ExternalCallGuard calls;

    private final StringRedisTemplate redis;
    private final OsrmRouteClient routeClient;
    private final OpenMeteoWeatherClient weatherClient;
    private final FrankfurterExchangeClient exchangeClient;
    private final StubExternalDataAdapter fallback;

    @Autowired
    public CachedExternalDataAdapter(
            StringRedisTemplate redis,
            OsrmRouteClient routeClient,
            OpenMeteoWeatherClient weatherClient,
            FrankfurterExchangeClient exchangeClient,
            StubExternalDataAdapter fallback,
            @Value("${coldtrip.external.request-budget-ms:3000}") long requestBudgetMs,
            @Value("${coldtrip.external.call-timeout-ms:1500}") long callTimeoutMs,
            @Value("${coldtrip.external.cache-timeout-ms:100}") long cacheTimeoutMs) {
        this.calls = new ExternalCallGuard(Duration.ofMillis(requestBudgetMs),
                Duration.ofMillis(callTimeoutMs), Duration.ofMillis(cacheTimeoutMs));
        this.redis = redis;
        this.routeClient = routeClient;
        this.weatherClient = weatherClient;
        this.exchangeClient = exchangeClient;
        this.fallback = fallback;
    }

    CachedExternalDataAdapter(StringRedisTemplate redis, OsrmRouteClient routeClient,
                              OpenMeteoWeatherClient weatherClient, FrankfurterExchangeClient exchangeClient,
                              StubExternalDataAdapter fallback) {
        this(redis, routeClient, weatherClient, exchangeClient, fallback, 3000, 1500, 100);
    }

    @Override
    public RouteInfo getRouteTime(double startLat, double startLng, double endLat, double endLng) {
        OsrmRouteClient.validateCoordinate(startLat, startLng);
        OsrmRouteClient.validateCoordinate(endLat, endLng);
        if (startLat == endLat && startLng == endLng) {
            return new RouteInfo(0, false);
        }
        String key = routeCacheKey(startLat, startLng, endLat, endLng);
        return fetchWithCache(
                Provider.ROUTE, key, ROUTE_TTL,
                raw -> new RouteInfo(Integer.parseInt(raw), false),
                info -> info.durationMinutes() >= 0,
                info -> Integer.toString(info.durationMinutes()),
                () -> new RouteInfo(routeClient.fetchRouteMinutes(startLat, startLng, endLat, endLng), false),
                () -> estimateRouteTime(startLat, startLng, endLat, endLng));
    }

    @Override
    public WeatherInfo getForecastTemp(String cityCode, LocalDate date) {
        if (cityCode == null || cityCode.isBlank() || date == null) {
            return fallback.getForecastTemp(cityCode, date);
        }
        String normalizedCity = cityCode.trim().toUpperCase(Locale.ROOT);
        String key = weatherCacheKey(normalizedCity, date);
        return fetchWithCache(
                Provider.WEATHER, key, WEATHER_TTL,
                raw -> new WeatherInfo(Double.parseDouble(raw), false),
                info -> Double.isFinite(info.temperatureCelsius()),
                info -> Double.toString(info.temperatureCelsius()),
                () -> new WeatherInfo(weatherClient.fetchDailyMaxTemp(normalizedCity, date), false),
                () -> fallback.getForecastTemp(cityCode, date));
    }

    @Override
    public ExchangeRateInfo getJpyToUsdRate() {
        return fetchWithCache(
                Provider.EXCHANGE, EXCHANGE_CACHE_KEY, EXCHANGE_TTL,
                raw -> new ExchangeRateInfo(new BigDecimal(raw), false),
                info -> info.usdPerJpy().signum() > 0,
                info -> info.usdPerJpy().toPlainString(),
                () -> new ExchangeRateInfo(exchangeClient.fetchJpyToUsdRate(), false),
                fallback::getJpyToUsdRate);
    }

    private RouteInfo estimateRouteTime(double startLat, double startLng, double endLat, double endLng) {
        double startLatitude = Math.toRadians(startLat);
        double endLatitude = Math.toRadians(endLat);
        double sinHalfLat = Math.sin((endLatitude - startLatitude) / 2);
        double sinHalfLng = Math.sin(Math.toRadians(endLng - startLng) / 2);
        double haversine = sinHalfLat * sinHalfLat
                + Math.cos(startLatitude) * Math.cos(endLatitude) * sinHalfLng * sinHalfLng;
        double distanceKm = 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(Math.clamp(haversine, 0.0, 1.0)));
        int minutes = (int) Math.ceil(distanceKm * ROAD_DISTANCE_FACTOR / FALLBACK_SPEED_KM_PER_HOUR * 60);
        return new RouteInfo(minutes, true);
    }

    private <T> T fetchWithCache(
            Provider provider,
            String key,
            Duration ttl,
            Function<String, T> parser,
            Predicate<T> isValid,
            Function<T, String> serializer,
            Supplier<T> remoteFetcher,
            Supplier<T> fallbackSupplier) {
        return calls.execute(provider, () -> readCache(key, parser, isValid), () -> {
            T fresh = remoteFetcher.get();
            if (!isValid.test(fresh)) {
                throw new IllegalStateException("외부 API 응답 값이 유효하지 않습니다.");
            }
            return fresh;
        }, fresh -> redis.opsForValue().set(key, serializer.apply(fresh), ttl), fallbackSupplier);
    }

    private <T> T readCache(String key, Function<String, T> parser, Predicate<T> isValid) {
        String raw = redis.opsForValue().get(key);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            T cached = parser.apply(raw);
            return isValid.test(cached) ? cached : null;
        } catch (RuntimeException ex) {
            // 손상된 값은 해당 키의 캐시 미스로만 처리한다. 다른 정상 캐시는 계속 사용한다.
            return null;
        }
    }

    static String routeCacheKey(double startLat, double startLng, double endLat, double endLng) {
        return String.format(Locale.ROOT, "coldtrip:route:%.5f:%.5f:%.5f:%.5f",
                startLat, startLng, endLat, endLng);
    }

    static String weatherCacheKey(String normalizedCity, LocalDate date) {
        return "coldtrip:weather:" + normalizedCity + ":" + date;
    }
}
