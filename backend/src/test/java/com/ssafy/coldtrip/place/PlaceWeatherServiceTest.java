package com.ssafy.coldtrip.place;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.WeatherInfo;
import com.ssafy.coldtrip.place.dto.PlaceWeather;
import com.ssafy.coldtrip.place.service.PlaceWeatherService;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class PlaceWeatherServiceTest {
    private final ExternalDataPort external = mock(ExternalDataPort.class);
    private final PlaceWeatherService service = new PlaceWeatherService(external);

    @Test
    void returnsForecastForSupportedCity() {
        LocalDate date = LocalDate.of(2026, 12, 22);
        when(external.getForecastTemp("TOKYO", date)).thenReturn(new WeatherInfo(12.4, false));
        PlaceWeather weather = service.forecast("tokyo", date);
        assertThat(weather.temperatureCelsius()).isEqualTo(12.4);
        assertThat(weather.degradedMode()).isFalse();
    }

    @Test
    void rejectsUnsupportedCity() {
        assertThat(assertThrows(ResponseStatusException.class,
                () -> service.forecast("UNKNOWN", LocalDate.now())).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
