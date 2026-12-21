package com.ssafy.coldtrip.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import com.ssafy.coldtrip.ai.service.VectorDocumentIndexer;
import com.ssafy.coldtrip.news.dto.NewsDto;
import com.ssafy.coldtrip.news.mapper.NewsMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

class StoredNewsIndexerTest {

    @SuppressWarnings("unchecked")
    @Test
    void retriesFailedDocumentWithTheSameStableIdWithoutDeletingTheDatabaseRow() {
        var mapper = mock(NewsMapper.class);
        ObjectProvider<VectorDocumentIndexer> provider = mock(ObjectProvider.class);
        var attempts = new AtomicInteger();
        var indexedIds = new ArrayList<String>();
        VectorDocumentIndexer vectorIndexer = (id, text, metadata) -> {
            if ("travel-news:1".equals(id) && attempts.getAndIncrement() == 0) {
                throw new IllegalStateException("embedding unavailable");
            }
            indexedIds.add(id);
        };
        when(provider.getIfAvailable()).thenReturn(vectorIndexer);
        when(mapper.findAllForIndex()).thenReturn(List.of(
                news(1, "France"), news(2, "Japan")));
        var indexer = new StoredNewsIndexer(mapper, provider);

        var first = indexer.indexStored();
        var retry = indexer.indexStored();

        assertThat(first.indexed()).isEqualTo(1);
        assertThat(first.failed()).isEqualTo(1);
        assertThat(first.attempted()).isTrue();
        assertThat(retry.indexed()).isEqualTo(1);
        assertThat(retry.failed()).isZero();
        assertThat(indexedIds).containsExactly("travel-news:2", "travel-news:1");
    }

    @SuppressWarnings("unchecked")
    @Test
    void skipsUnchangedNewsAndReindexesOnlyUpdatedContent() {
        var mapper = mock(NewsMapper.class);
        ObjectProvider<VectorDocumentIndexer> provider = mock(ObjectProvider.class);
        var indexedIds = new ArrayList<String>();
        when(provider.getIfAvailable()).thenReturn((id, text, metadata) -> indexedIds.add(id));
        when(mapper.findAllForIndex()).thenReturn(List.of(
                news(1, "France"), news(2, "Japan")));
        var indexer = new StoredNewsIndexer(mapper, provider);

        var first = indexer.indexStored();
        var unchanged = indexer.indexStored();
        when(mapper.findAllForIndex()).thenReturn(List.of(
                news(1, "France travel advice updated"), news(2, "Japan")));
        var changed = indexer.indexStored();

        assertThat(first.indexed()).isEqualTo(2);
        assertThat(unchanged.indexed()).isZero();
        assertThat(unchanged.failed()).isZero();
        assertThat(changed.indexed()).isEqualTo(1);
        assertThat(indexedIds).containsExactly(
                "travel-news:1", "travel-news:2", "travel-news:1");
    }

    @SuppressWarnings("unchecked")
    @Test
    void rebuildsEveryStoredDocumentAfterRestartWithStableIdAndOriginalUrl() {
        var mapper = mock(NewsMapper.class);
        var stored = List.of(news(1, "France"), news(2, "Japan"));
        when(mapper.findAllForIndex()).thenReturn(stored);
        var beforeRestart = new ArrayList<String>();
        var afterRestart = new ArrayList<String>();
        var urls = new ArrayList<String>();

        var firstProvider = providerReturning((id, text, metadata) -> beforeRestart.add(id));
        assertThat(new StoredNewsIndexer(mapper, firstProvider).indexStored().indexed()).isEqualTo(2);
        var restartedProvider = providerReturning((id, text, metadata) -> {
            afterRestart.add(id);
            urls.add(String.valueOf(metadata.get("url")));
        });
        var restored = new StoredNewsIndexer(mapper, restartedProvider).indexStored();

        assertThat(restored.indexed()).isEqualTo(2);
        assertThat(restored.failed()).isZero();
        assertThat(afterRestart).containsExactlyElementsOf(beforeRestart);
        assertThat(afterRestart).containsExactly("travel-news:1", "travel-news:2");
        assertThat(urls).containsExactly(
                "https://www.gov.uk/news/1", "https://www.gov.uk/news/2");
    }

    @SuppressWarnings("unchecked")
    @Test
    void reportsNotAttemptedWhenNoVectorIndexerIsActive() {
        var mapper = mock(NewsMapper.class);
        ObjectProvider<VectorDocumentIndexer> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);

        var summary = new StoredNewsIndexer(mapper, provider).indexStored();

        assertThat(summary.indexed()).isZero();
        assertThat(summary.failed()).isZero();
        assertThat(summary.attempted()).isFalse();
    }

    private static NewsDto.Item news(long id, String title) {
        LocalDateTime time = LocalDateTime.of(2026, 12, 18, 8, 0);
        return new NewsDto.Item(id, "PARIS", title, "https://www.gov.uk/news/" + id,
                "GOV.UK", time, time);
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<VectorDocumentIndexer> providerReturning(
            VectorDocumentIndexer indexer) {
        ObjectProvider<VectorDocumentIndexer> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(indexer);
        return provider;
    }
}
