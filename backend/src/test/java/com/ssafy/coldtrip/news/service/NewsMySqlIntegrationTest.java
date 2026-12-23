package com.ssafy.coldtrip.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.ssafy.coldtrip.news.client.NewsFeedClient;
import com.ssafy.coldtrip.news.client.NewsFeedItem;
import com.ssafy.coldtrip.news.client.NewsFeedSource;
import com.ssafy.coldtrip.news.mapper.NewsMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@EnabledIfEnvironmentVariable(named = "COLDTRIP_LIVE_DB_CHECK", matches = "true")
@SpringBootTest(properties = "coldtrip.security.jwt.secret=news-live-db-check-fake-secret-32-bytes")
class NewsMySqlIntegrationTest {
    private static final LocalDateTime PUBLISHED = LocalDateTime.of(2026, 12, 18, 8, 0);
    private static final String BUSAN_ID_QUERY = "https://www.gov.uk/verify-news?id=42";
    private static final String TEST_URL_PREFIX = "https://www.gov.uk/verify-";

    @Autowired
    private NewsCollector collector;
    @Autowired
    private NewsMapper news;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private NewsFeedClient client;
    @MockitoBean
    private StoredNewsIndexStartup startup;

    @BeforeEach
    @AfterEach
    void clearSyntheticNews() {
        jdbc.update("DELETE FROM travel_news WHERE url LIKE ?", TEST_URL_PREFIX + "%");
    }

    @Test
    void repeatedUpdateConcurrentCollectionAndCitySearchUseRealMySql() throws Exception {
        var busan = new NewsFeedItem("BUSAN", "부산 옛 제목",
                "https://www.gov.uk/verify-news?id=42&utm_source=feed#top", "GOV.UK", PUBLISHED);
        var common = new NewsFeedItem(null, "공통 안내",
                "https://www.gov.uk/verify-common?id=7", "GOV.UK", PUBLISHED.plusHours(2));
        when(client.fetch(any(NewsFeedSource.class))).thenReturn(List.of(busan, common));

        var first = collector.collect();
        var repeated = collector.collect();
        long storedId = jdbc.queryForObject(
                "SELECT id FROM travel_news WHERE url = ?", Long.class, BUSAN_ID_QUERY);

        assertThat(first.totalStored()).isEqualTo(2);
        assertThat(repeated.totalStored()).isEqualTo(2);
        assertThat(first.indexAttempted()).isFalse();
        assertThat(first.indexed()).isZero();
        assertThat(first.indexFailed()).isZero();

        var updatedBusan = new NewsFeedItem("BUSAN", "부산 새 제목",
                "https://www.gov.uk/verify-news?utm_campaign=two&id=42&fbclid=x#later",
                "GOV.UK", PUBLISHED.plusHours(4));
        var tokyo = new NewsFeedItem("TOKYO", "도쿄 안내",
                "https://www.gov.uk/verify-tokyo?id=99", "GOV.UK", PUBLISHED.plusHours(3));
        when(client.fetch(any(NewsFeedSource.class)))
                .thenReturn(List.of(updatedBusan, tokyo, common));

        var updated = collector.collect();
        long updatedId = jdbc.queryForObject(
                "SELECT id FROM travel_news WHERE url = ?", Long.class, BUSAN_ID_QUERY);
        var busanAndCommon = news.findLatest("BUSAN", 5);

        assertThat(updated.totalStored()).isEqualTo(3);
        assertThat(updatedId).isEqualTo(storedId);
        assertThat(jdbc.queryForObject(
                "SELECT title FROM travel_news WHERE id = ?", String.class, storedId))
                .isEqualTo("부산 새 제목");
        assertThat(busanAndCommon).extracting(item -> item.cityCode())
                .containsExactly("BUSAN", null);
        assertThat(busanAndCommon.get(0).title()).isEqualTo("부산 새 제목");

        var concurrentItem = new NewsFeedItem("PARIS", "동시 수집 안내",
                "https://www.gov.uk/verify-concurrent?id=5", "GOV.UK", PUBLISHED.plusHours(5));
        when(client.fetch(any(NewsFeedSource.class))).thenReturn(List.of(concurrentItem));
        var executor = Executors.newFixedThreadPool(2);
        try {
            var left = executor.submit(() -> collector.collect());
            var right = executor.submit(() -> collector.collect());
            assertThat(left.get(20, TimeUnit.SECONDS).totalStored()).isEqualTo(4);
            assertThat(right.get(20, TimeUnit.SECONDS).totalStored()).isEqualTo(4);
        } finally {
            executor.shutdownNow();
        }
        assertThat(news.count()).isEqualTo(4);
    }
}
