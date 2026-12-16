package com.ssafy.coldtrip.external.adapter;

import com.ssafy.coldtrip.external.port.ExchangeRateInfo;
import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.RouteInfo;
import com.ssafy.coldtrip.external.port.WeatherInfo;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

@Component
public class StubExternalDataAdapter implements ExternalDataPort {

    @Override
    public RouteInfo getRouteTime(double startLat, double startLng, double endLat, double endLng) {
        return new RouteInfo(20, true);
    }

    @Override
    public WeatherInfo getForecastTemp(String cityCode, LocalDate date) {
        return new WeatherInfo(28.0, true);
    }

    @Override
    public ExchangeRateInfo getJpyToUsdRate() {
        return new ExchangeRateInfo(new BigDecimal("0.00689655"), true);
    }
}
