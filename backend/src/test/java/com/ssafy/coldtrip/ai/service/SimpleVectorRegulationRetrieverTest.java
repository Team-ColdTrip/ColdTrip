package com.ssafy.coldtrip.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.SimpleVectorStore;

class SimpleVectorRegulationRetrieverTest {

    @Test
    void embeddingFailureLeavesTheApplicationUsableWithoutSources() {
        var store = mock(SimpleVectorStore.class);
        var catalog = mock(RegulationCatalog.class);
        whenCatalog(catalog);
        doThrow(new IllegalStateException("embedding unavailable")).when(store).add(anyList());
        var retriever = new SimpleVectorRegulationRetriever(store, catalog);

        retriever.index();

        assertThat(retriever.retrieve("야외 체류", "BUSAN")).isEmpty();
    }

    private static void whenCatalog(RegulationCatalog catalog) {
        org.mockito.Mockito.when(catalog.all()).thenReturn(List.of(new RegulationSource(
                "cdc", "CDC", "https://www.cdc.gov/", "2026-07-14", "보관", "요약")));
    }
}
