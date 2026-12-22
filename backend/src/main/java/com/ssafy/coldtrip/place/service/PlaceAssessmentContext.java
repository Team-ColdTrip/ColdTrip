package com.ssafy.coldtrip.place.service;

public record PlaceAssessmentContext(String title, String placeType, long reviewCount,
                                     long warningCount, Double averageRating) {
}
