package com.ssafy.coldtrip.community.dto;

import java.time.LocalDateTime;

public final class ReviewDto {
    private ReviewDto() { }

    public record Create(String placeId, String content) { }
    public record Update(String content) { }
    public record Review(long id, String placeId, long memberId, String nickname,
                         String content, LocalDateTime createdAt, LocalDateTime updatedAt) { }
    public record Summary(String placeId, long count, String latestContent) { }
}
