package com.ssafy.coldtrip.place.dto;

public record PlaceSearchResult(Long placeId, String title, String category, double lat, double lng,
                                String source, String address, String externalId) {
}
