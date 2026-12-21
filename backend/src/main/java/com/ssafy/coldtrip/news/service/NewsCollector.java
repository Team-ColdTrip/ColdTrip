package com.ssafy.coldtrip.news.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.ssafy.coldtrip.news.client.NewsFeedClient;
import com.ssafy.coldtrip.news.client.NewsFeedItem;
import com.ssafy.coldtrip.news.client.NewsFeedSource;
import com.ssafy.coldtrip.news.client.NewsFeedSourceCatalog;
import com.ssafy.coldtrip.news.mapper.NewsMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** 스케줄러와 수동 검증이 함께 호출하는 단일 뉴스 수집 흐름이다. */
@Service
public class NewsCollector {
    private static final Logger log = LoggerFactory.getLogger(NewsCollector.class);
    private final List<NewsFeedSource> sources;
    private final NewsFeedClient client;
    private final NewsUrlNormalizer normalizer;
    private final NewsMapper mapper;
    private final StoredNewsIndexer indexer;

    public NewsCollector(NewsFeedSourceCatalog catalog, NewsFeedClient client,
            NewsUrlNormalizer normalizer, NewsMapper mapper, StoredNewsIndexer indexer) {
        this.sources = catalog.all();
        this.client = client;
        this.normalizer = normalizer;
        this.mapper = mapper;
        this.indexer = indexer;
    }

    @Scheduled(cron = "0 0 */6 * * *", zone = "UTC")
    public CollectionSummary scheduledCollect() {
        CollectionSummary summary = collect();
        log.info("Travel news collection: fetched={}, unique={}, failedSources={}, indexFailed={}",
                summary.fetched(), summary.uniqueUrls(), summary.failedSources().size(),
                summary.indexFailed());
        return summary;
    }

    public CollectionSummary collect() {
        int fetched = 0;
        List<String> failedSources = new ArrayList<>();
        Map<String, NewsFeedItem> unique = new LinkedHashMap<>();
        for (NewsFeedSource source : sources) {
            try {
                List<NewsFeedItem> items = client.fetch(source);
                fetched += items.size();
                for (NewsFeedItem item : items) {
                    String normalizedUrl = normalizer.normalize(item.url());
                    unique.putIfAbsent(normalizedUrl, new NewsFeedItem(
                            item.cityCode(), item.title(), normalizedUrl, item.source(), item.publishedAt()));
                }
            } catch (RuntimeException exception) {
                failedSources.add(source.id());
                log.warn("News source {} failed ({}).", source.id(), exception.getClass().getSimpleName());
            }
        }

        for (NewsFeedItem item : unique.values()) {
            mapper.upsert(item.cityCode(), item.title(), item.url(), item.source(), item.publishedAt());
        }
        StoredNewsIndexer.IndexSummary indexed = indexer.indexStored();
        return new CollectionSummary(sources.size(), fetched, unique.size(), failedSources,
                mapper.count(), indexed.indexed(), indexed.failed(), indexed.attempted());
    }

    public record CollectionSummary(int sourceCount, int fetched, int uniqueUrls,
                                    List<String> failedSources, long totalStored,
                                    int indexed, int indexFailed, boolean indexAttempted) {
        public CollectionSummary {
            failedSources = List.copyOf(failedSources);
        }
    }
}
