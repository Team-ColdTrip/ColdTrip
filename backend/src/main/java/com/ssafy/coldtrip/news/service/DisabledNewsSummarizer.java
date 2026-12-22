package com.ssafy.coldtrip.news.service;

import java.util.Optional;

import com.ssafy.coldtrip.news.dto.NewsDto;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!ai-live")
public class DisabledNewsSummarizer implements NewsSummarizer {
    @Override
    public Optional<LocalizedNews> summarize(NewsDto.Item item, String content) {
        return Optional.empty();
    }
}
