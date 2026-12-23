package com.ssafy.coldtrip.place.service;

import java.util.List;

public record PlaceAssessmentContext(String title, String placeType, long reviewCount,
                                     long warningCount, Double averageRating, List<String> reviews) {
}
