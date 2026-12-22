package com.ssafy.coldtrip.place.service;

import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.WeatherInfo;
import com.ssafy.coldtrip.place.dto.PlaceWeather;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PlaceWeatherService {
    private static final Set<String> CITIES = Set.of("BUSAN", "FUKUOKA", "TOKYO", "OSAKA", "BANGKOK", "PARIS");
    private final ExternalDataPort external;

    public PlaceWeatherService(ExternalDataPort external) {
        this.external = external;
    }

    public PlaceWeather forecast(String city, LocalDate date) {
        if (city == null || city.isBlank() || date == null) throw invalid();
        String cityCode = city.strip().toUpperCase(Locale.ROOT);
        if (!CITIES.contains(cityCode)) throw invalid();
        WeatherInfo weather = external.getForecastTemp(cityCode, date);
        return new PlaceWeather(cityCode, date, weather.temperatureCelsius(), weather.degradedMode());
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "도시와 날짜를 확인해 주세요.");
    }
}
