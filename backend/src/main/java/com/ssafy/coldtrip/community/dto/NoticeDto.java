package com.ssafy.coldtrip.community.dto;

import java.time.LocalDateTime;

public final class NoticeDto {
    private NoticeDto() { }
    public record Input(String title, String content) { }
    public record Notice(long id, Long authorId, String nickname, String title, String content,
                         LocalDateTime createdAt, LocalDateTime updatedAt) { }
}
