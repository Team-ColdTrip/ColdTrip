package com.ssafy.coldtrip.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.ssafy.coldtrip.news.client.NewsFeedClient;
import com.ssafy.coldtrip.news.client.NewsFeedItem;
import com.ssafy.coldtrip.news.client.NewsFeedSource;
import com.ssafy.coldtrip.news.client.NewsFeedSourceCatalog;
import com.ssafy.coldtrip.news.dto.NewsDto;
import com.ssafy.coldtrip.news.mapper.NewsMapper;
import org.junit.jupiter.api.Test;

class NewsCollectorTest {
    private static final LocalDateTime PUBLISHED = LocalDateTime.of(2026, 12, 18, 8, 0);
    private static final NewsFeedSource FAILED =
            new NewsFeedSource("failed", "Bad Feed", "https://bad.example/feed", "bad.example",
                    null, Map.of(), "6h", "UTC");
    private static final NewsFeedSource GOOD =
            new NewsFeedSource("good", "Good Feed", "https://good.example/feed", "good.example",
                    null, Map.of(), "6h", "UTC");

    @Test
    void continuesAfterOneSourceFailsAndSkipsTrackingDuplicates() {
        var catalog = mock(NewsFeedSourceCatalog.class);
        var client = mock(NewsFeedClient.class);
        var mapper = new MemoryMapper();
        var indexer = mock(StoredNewsIndexer.class);
        when(catalog.all()).thenReturn(List.of(FAILED, GOOD));
        when(client.fetch(FAILED)).thenThrow(new IllegalStateException("timeout"));
        when(client.fetch(GOOD)).thenReturn(List.of(
                item("France", "https://good.example/news?id=42&utm_source=one#top"),
                item("France", "https://good.example/news?id=42&utm_campaign=two#bottom")));
        when(indexer.indexStored()).thenReturn(new StoredNewsIndexer.IndexSummary(1, 0));

        var summary = new NewsCollector(catalog, client, new NewsUrlNormalizer(), mapper, indexer).collect();

        assertThat(summary.failedSources()).containsExactly("failed");
        assertThat(summary.fetched()).isEqualTo(2);
        assertThat(summary.uniqueUrls()).isEqualTo(1);
        assertThat(summary.totalStored()).isEqualTo(1);
        assertThat(mapper.rows.keySet()).containsExactly("https://good.example/news?id=42");
    }

    @Test
    void repeatedFeedKeepsCountAndOneNewItemIncrementsIt() {
        var catalog = mock(NewsFeedSourceCatalog.class);
        var client = mock(NewsFeedClient.class);
        var mapper = new MemoryMapper();
        var indexer = mock(StoredNewsIndexer.class);
        var first = item("France", "https://good.example/news?id=42&utm_source=x");
        var second = item("Japan", "https://good.example/news?id=43");
        when(catalog.all()).thenReturn(List.of(GOOD));
        when(client.fetch(GOOD)).thenReturn(List.of(first));
        when(indexer.indexStored()).thenReturn(new StoredNewsIndexer.IndexSummary(1, 0));
        var collector = new NewsCollector(catalog, client, new NewsUrlNormalizer(), mapper, indexer);

        assertThat(collector.collect().totalStored()).isEqualTo(1);
        assertThat(collector.collect().totalStored()).isEqualTo(1);
        when(client.fetch(GOOD)).thenReturn(List.of(first, second));
        assertThat(collector.collect().totalStored()).isEqualTo(2);
    }

    @Test
    void updatingTheSameUrlKeepsItsStoredIdAndChangesTheTitle() {
        var catalog = mock(NewsFeedSourceCatalog.class);
        var client = mock(NewsFeedClient.class);
        var mapper = new MemoryMapper();
        var indexer = mock(StoredNewsIndexer.class);
        when(catalog.all()).thenReturn(List.of(GOOD));
        when(client.fetch(GOOD)).thenReturn(List.of(item("France", "https://good.example/news?id=42")));
        when(indexer.indexStored()).thenReturn(new StoredNewsIndexer.IndexSummary(1, 0));
        var collector = new NewsCollector(catalog, client, new NewsUrlNormalizer(), mapper, indexer);

        collector.collect();
        long storedId = mapper.rows.get("https://good.example/news?id=42").id();
        when(client.fetch(GOOD)).thenReturn(List.of(
                item("France travel advice updated", "https://good.example/news?id=42&utm_source=feed")));
        var summary = collector.collect();

        assertThat(summary.totalStored()).isEqualTo(1);
        assertThat(mapper.rows.get("https://good.example/news?id=42").id()).isEqualTo(storedId);
        assertThat(mapper.rows.get("https://good.example/news?id=42").title())
                .isEqualTo("France travel advice updated");
    }

    private static NewsFeedItem item(String title, String url) {
        return new NewsFeedItem("PARIS", title, url, "Good Feed", PUBLISHED);
    }

    private static final class MemoryMapper implements NewsMapper {
        private final Map<String, NewsDto.Item> rows = new LinkedHashMap<>();
        private long nextId;

        @Override
        public synchronized int upsert(String cityCode, String title, String url,
                                       String source, LocalDateTime publishedAt) {
            NewsDto.Item existing = rows.get(url);
            long id = existing == null ? ++nextId : existing.id();
            LocalDateTime collectedAt = existing == null ? PUBLISHED.plusHours(1) : existing.collectedAt();
            rows.put(url, new NewsDto.Item(id, cityCode, title, url, source, publishedAt, collectedAt));
            return existing == null ? 1 : 0;
        }

        @Override
        public List<NewsDto.Item> findLatest(String cityCode, int limit) {
            return List.of();
        }

        @Override
        public List<NewsDto.Item> findAllForIndex() {
            return List.of();
        }

        @Override
        public List<NewsDto.Item> findPendingSummary(int limit) {
            return List.of();
        }

        @Override
        public int updateLocalized(long id, String titleKo, String summaryKo) {
            return 1;
        }
        @Override
        public long count() {
            return rows.size();
        }
    }
}
