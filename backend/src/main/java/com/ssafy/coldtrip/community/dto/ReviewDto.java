package com.ssafy.coldtrip.community.dto;

import java.time.LocalDateTime;
import java.util.List;

public final class ReviewDto {
    private ReviewDto() { }

    public record Create(String placeId, String content) { }
    public record Update(String content) { }
    public record Classification(List<String> tags, boolean warning, String source) { }
    public record Review(long id, String placeId, long memberId, String nickname, String content,
                         List<String> tags, boolean warning, String classificationSource,
                         LocalDateTime createdAt, LocalDateTime updatedAt) { }
    public record ReviewRow(long id, String placeId, long memberId, String nickname, String content,
                            String tags, boolean warning, String classificationSource,
                            LocalDateTime createdAt, LocalDateTime updatedAt) { }
    public record Page(List<Review> items, long total, int page, int size, String aiSummary) { }
    public record Summary(String placeId, long count, String latestContent) { }
    public record PlaceSummary(String placeId, long spotId, String name, String cityCode, String address,
                               String type, boolean warning, long count, String latestContent, String aiSummary) { }
    public record Pending(long spotId, String title, String placeType, long total, long warnings, String revision) { }
    public record Stats(long count, long warningCount, Double averageRating) { }
}
