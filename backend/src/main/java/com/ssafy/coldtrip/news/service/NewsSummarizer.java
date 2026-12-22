package com.ssafy.coldtrip.news.service;

import java.util.Optional;

import com.ssafy.coldtrip.news.dto.NewsDto;

public interface NewsSummarizer {
    Optional<LocalizedNews> summarize(NewsDto.Item item, String content);
}
