package com.ssafy.coldtrip.place.dto;

public record PlaceResolveRequest(
        String source,
        String externalId,
        String title,
        String category,
        String placeType,
        String cityCode,
        String address,
        Double lat,
        Double lng,
        String imageUrl) {
}
