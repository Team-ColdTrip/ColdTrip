package com.ssafy.coldtrip.news.dto;

import java.time.LocalDateTime;

public final class NewsDto {
    private NewsDto() {
    }

    public record Item(long id, String cityCode, String title, String url, String source,
                       LocalDateTime publishedAt, LocalDateTime collectedAt,
                       String titleKo, String summaryKo) {
        public Item(long id, String cityCode, String title, String url, String source,
                LocalDateTime publishedAt, LocalDateTime collectedAt) {
            this(id, cityCode, title, url, source, publishedAt, collectedAt, null, null);
        }
    }
}
