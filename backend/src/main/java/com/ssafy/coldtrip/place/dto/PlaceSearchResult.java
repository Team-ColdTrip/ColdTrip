package com.ssafy.coldtrip.place.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

public record PlaceSearchResult(Long placeId, String title, String category, double lat, double lng,
                                String source, String address, String externalId,
                                @JsonInclude(JsonInclude.Include.NON_NULL) PlacePhoto photo,
                                @JsonInclude(JsonInclude.Include.NON_NULL) Integer contentType) {
    public PlaceSearchResult(Long placeId, String title, String category, double lat, double lng, String source,
            String address, String externalId) {
        this(placeId, title, category, lat, lng, source, address, externalId, null, null);
    }

    public PlaceSearchResult(Long placeId, String title, String category, double lat, double lng, String source,
            String address, String externalId, PlacePhoto photo) {
        this(placeId, title, category, lat, lng, source, address, externalId, photo, null);
    }
}
