package com.ssafy.coldtrip.place.dto;

import java.time.LocalDate;

public record PlaceWeather(String cityCode, LocalDate date, double temperatureCelsius, boolean degradedMode) {
}
