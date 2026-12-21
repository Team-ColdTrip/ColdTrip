package com.ssafy.coldtrip.place.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PlacePhoto(String url, String source, String filePage, String artist, String license, String licenseUrl) {
}
