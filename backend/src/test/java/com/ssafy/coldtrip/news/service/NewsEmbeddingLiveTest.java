package com.ssafy.coldtrip.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import com.ssafy.coldtrip.ai.service.VectorDocumentIndexer;
import com.ssafy.coldtrip.news.mapper.NewsMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@ActiveProfiles("ai-live")
@EnabledIfEnvironmentVariable(named = "COLDTRIP_LIVE_NEWS_EMBEDDING_CHECK", matches = "true")
@SpringBootTest(properties = "coldtrip.security.jwt.secret=news-live-embedding-check-fake-secret-32-bytes")
class NewsEmbeddingLiveTest {
    private static final LocalDateTime PUBLISHED = LocalDateTime.of(2026, 12, 21, 8, 0);
    private static final String TEST_URL_PREFIX = "https://www.gov.uk/verify-";

    @Autowired
    private NewsMapper news;
    @Autowired
    private ObjectProvider<VectorDocumentIndexer> indexers;
    @Autowired
    private SimpleVectorStore vectors;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private StoredNewsIndexStartup startup;

    @BeforeEach
    @AfterEach
    void clearSyntheticNews() {
        jdbc.update("DELETE FROM travel_news WHERE url LIKE ?", TEST_URL_PREFIX + "%");
    }

    @SuppressWarnings("unchecked")
    @Test
    void keepsOriginalsWhenEmbeddingFailsAndFindsRestoredNewsAfterRestart() {
        String japanUrl = "https://www.gov.uk/verify-news-embedding?id=41";
        String franceUrl = "https://www.gov.uk/verify-news-embedding?id=42";
        news.upsert("TOKYO", "Severe storm travel warning for southern Japan",
                japanUrl, "GOV.UK", PUBLISHED);
        news.upsert("PARIS", "Rail strike guidance for visitors travelling in France",
                franceUrl, "GOV.UK", PUBLISHED.plusHours(1));
        var stored = news.findAllForIndex().stream()
                .filter(item -> item.url().startsWith(TEST_URL_PREFIX))
                .toList();
        long japanId = stored.stream().filter(item -> japanUrl.equals(item.url()))
                .findFirst().orElseThrow().id();
        var scopedNews = mock(NewsMapper.class);
        when(scopedNews.findAllForIndex()).thenReturn(stored);

        ObjectProvider<VectorDocumentIndexer> unavailable = mock(ObjectProvider.class);
        when(unavailable.getIfAvailable()).thenReturn((id, text, metadata) -> {
            throw new IllegalStateException("embedding provider unavailable");
        });
        var outage = new StoredNewsIndexer(scopedNews, unavailable).indexStored();

        assertThat(outage.indexed()).isZero();
        assertThat(outage.failed()).isEqualTo(2);
        assertThat(news.findAllForIndex()).extracting(item -> item.url())
                .filteredOn(url -> url.startsWith(TEST_URL_PREFIX))
                .containsExactly(japanUrl, franceUrl);

        // 새 인스턴스는 휘발성 벡터 저장소가 비워진 재기동과 같다.
        var restarted = new StoredNewsIndexer(scopedNews, indexers).indexStored();
        var newsFilter = new FilterExpressionBuilder().eq("type", "news").build();
        var result = vectors.similaritySearch(SearchRequest.builder()
                .query("storm warning for travel to Japan")
                .topK(2).similarityThreshold(0.0).filterExpression(newsFilter).build());

        assertThat(restarted.indexed()).isEqualTo(2);
        assertThat(restarted.failed()).isZero();
        assertThat(result).isNotEmpty();
        assertThat(result).anySatisfy(document -> {
            assertThat(document.getId()).isEqualTo("travel-news:" + japanId);
            assertThat(document.getMetadata()).containsEntry("url", japanUrl);
        });
    }
}
