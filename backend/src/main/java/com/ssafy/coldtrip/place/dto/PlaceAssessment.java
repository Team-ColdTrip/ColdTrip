package com.ssafy.coldtrip.place.dto;

import java.util.List;

public record PlaceAssessment(String level, String headline, String summary,
                              List<String> evidence, String source) {
}
