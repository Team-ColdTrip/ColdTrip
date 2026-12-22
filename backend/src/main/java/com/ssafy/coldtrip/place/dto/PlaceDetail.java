package com.ssafy.coldtrip.place.dto;

public record PlaceDetail(
        String placeId,
        long spotId,
        String title,
        String cityCode,
        String placeType,
        String category,
        String address,
        double lat,
        double lng,
        String source,
        String externalId,
        String imageUrl,
        PlacePhoto photo,
        PlaceAssessment assessment,
        ReviewStats reviewStats) {

    public record ReviewStats(long count, long warningCount, Double averageRating) {
    }
}
