package com.ssafy.coldtrip.external.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.coldtrip.external.port.ExternalDataPort;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.core.StringRedisTemplate;

class ExternalAdapterContextTest {

    private final OsrmRouteClient route = mock(OsrmRouteClient.class);
    private final OpenMeteoWeatherClient weather = mock(OpenMeteoWeatherClient.class);
    private final FrankfurterExchangeClient exchange = mock(FrankfurterExchangeClient.class);
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(StubExternalDataAdapter.class, CachedExternalDataAdapter.class)
            .withBean(StringRedisTemplate.class, () -> mock(StringRedisTemplate.class))
            .withBean(OsrmRouteClient.class, () -> route)
            .withBean(OpenMeteoWeatherClient.class, () -> weather)
            .withBean(FrankfurterExchangeClient.class, () -> exchange);

    @Test
    void defaultContextUsesStubWithoutExternalRequests() {
        context.run(ctx -> {
            assertThat(ctx).doesNotHaveBean(CachedExternalDataAdapter.class);
            ExternalDataPort port = ctx.getBean(ExternalDataPort.class);
            assertThat(port).isInstanceOf(StubExternalDataAdapter.class);
            assertThat(port.getForecastTemp("BUSAN", LocalDate.of(2026, 12, 21)).degradedMode()).isTrue();
            port.getJpyToUsdRate();
            port.getRouteTime(35.1, 129.0, 35.2, 129.1);
            verifyNoInteractions(route, weather, exchange);
        });
    }

    @Test
    void explicitOptInSelectsCachedAdapter() {
        context.withPropertyValues("coldtrip.external.enabled=true").run(ctx -> {
            assertThat(ctx).hasSingleBean(CachedExternalDataAdapter.class);
            assertThat(ctx.getBean(ExternalDataPort.class)).isInstanceOf(CachedExternalDataAdapter.class);
            verifyNoInteractions(route, weather, exchange);
        });
    }
}
