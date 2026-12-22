package com.ssafy.coldtrip.community.dto;

import java.time.LocalDateTime;

public final class HotplaceDto {
    private HotplaceDto() { }

    public record Input(String cityCode, String title, String description, String category,
                        Double lat, Double lng, String imageUrl) { }

    public record Hotplace(long id, long memberId, String nickname, String cityCode, String title,
                           String description, String category, double lat, double lng,
                           String imageUrl, LocalDateTime createdAt, LocalDateTime updatedAt) { }
}
