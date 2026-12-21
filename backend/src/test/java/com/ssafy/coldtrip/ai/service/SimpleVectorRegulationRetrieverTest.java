package com.ssafy.coldtrip.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;

class SimpleVectorRegulationRetrieverTest {

    @Test
    void embeddingFailureLeavesTheApplicationUsableWithoutSources() {
        var store = mock(SimpleVectorStore.class);
        var catalog = mock(RegulationCatalog.class);
        when(catalog.all()).thenReturn(List.of(usSource()));
        doThrow(new IllegalStateException("embedding unavailable")).when(store).add(anyList());
        var retriever = new SimpleVectorRegulationRetriever(store, catalog);

        retriever.index();

        assertThat(retriever.retrieve("야외 체류", "BUSAN")).isEmpty();
    }

    @Test
    void filtersByRegionBeforeSearchAndDropsForeignResults() {
        var store = mock(SimpleVectorStore.class);
        var catalog = mock(RegulationCatalog.class);
        var busanRule = new RegulationSource("busan-rule", "부산 보관 안내",
                "https://example.test/busan", "2026-12-18", "보관", "BUSAN", "부산 지역 안내");
        when(catalog.all()).thenReturn(List.of(usSource(), busanRule));
        when(store.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(
                new Document("busan-rule", "부산", Map.of()),
                new Document("cdc", "미국", Map.of())));
        var retriever = new SimpleVectorRegulationRetriever(store, catalog);

        retriever.index();
        var found = retriever.retrieve("야외 체류", "BUSAN");

        assertThat(found).extracting(RegulationSource::id).containsExactly("busan-rule");
        var request = ArgumentCaptor.forClass(SearchRequest.class);
        verify(store).similaritySearch(request.capture());
        assertThat(request.getValue().hasFilterExpression()).isTrue();
    }

    @Test
    void returnsNoSourceForBusanWhenOnlyForeignDocumentsExist() {
        var store = mock(SimpleVectorStore.class);
        var catalog = mock(RegulationCatalog.class);
        when(catalog.all()).thenReturn(List.of(usSource()));
        when(store.similaritySearch(any(SearchRequest.class)))
                .thenReturn(List.of(new Document("cdc", "미국", Map.of())));
        var retriever = new SimpleVectorRegulationRetriever(store, catalog);

        retriever.index();

        assertThat(retriever.retrieve("야외 체류", "BUSAN")).isEmpty();
        assertThat(usSource().appliesTo("BUSAN")).isFalse();
        assertThat(usSource().appliesTo("US")).isTrue();
    }

    private static RegulationSource usSource() {
        return new RegulationSource(
                "cdc", "CDC", "https://www.cdc.gov/", "2026-07-14", "보관", "US", "요약");
    }
}
