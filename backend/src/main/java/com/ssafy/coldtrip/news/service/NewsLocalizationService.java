package com.ssafy.coldtrip.news.service;

import com.ssafy.coldtrip.news.client.GovUkNewsContentClient;
import com.ssafy.coldtrip.news.mapper.NewsMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NewsLocalizationService {
    private static final Logger log = LoggerFactory.getLogger(NewsLocalizationService.class);
    private static final int BATCH_SIZE = 10;
    private final NewsMapper news;
    private final GovUkNewsContentClient content;
    private final NewsSummarizer summarizer;

    public NewsLocalizationService(NewsMapper news, GovUkNewsContentClient content, NewsSummarizer summarizer) {
        this.news = news;
        this.content = content;
        this.summarizer = summarizer;
    }

    public int localizePending() {
        int updated = 0;
        for (var item : news.findPendingSummary(BATCH_SIZE)) {
            try {
                var localized = summarizer.summarize(item, content.read(item));
                if (localized.isPresent()) {
                    updated += news.updateLocalized(item.id(), localized.get().titleKo(), localized.get().summaryKo());
                }
            } catch (RuntimeException exception) {
                log.warn("News localization skipped: id={}, reason={}", item.id(),
                        exception.getClass().getSimpleName());
            }
        }
        return updated;
    }
}
