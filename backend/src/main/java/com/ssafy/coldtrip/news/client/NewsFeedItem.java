package com.ssafy.coldtrip.news.client;

import java.time.LocalDateTime;

public record NewsFeedItem(String cityCode, String title, String url, String source,
                           LocalDateTime publishedAt) {
}
