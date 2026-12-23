package com.ssafy.coldtrip.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

class CuratedRegulationRetrieverTest {

    @Test
    void returnsOnlyDocumentsThatApplyToThePlanCity() {
        var catalog = mock(RegulationCatalog.class);
        var foreign = new RegulationSource("us-storage", "CDC", "https://example.test/us",
                "2026-07-14", "보관", "US", "보관 안내");
        var busan = new RegulationSource("busan-storage", "부산 보관 안내",
                "https://example.test/busan", "2026-12-18", "보관", "BUSAN", "야외 보관 안내");
        when(catalog.all()).thenReturn(List.of(foreign, busan));

        var found = new CuratedRegulationRetriever(catalog).retrieve("야외 체류", "BUSAN");

        assertThat(found).extracting(RegulationSource::id).containsExactly("busan-storage");
    }

    @Test
    void leavesNoSourceWhenOnlyForeignGuidanceExists() {
        var catalog = mock(RegulationCatalog.class);
        when(catalog.all()).thenReturn(List.of(new RegulationSource(
                "us-storage", "CDC", "https://example.test/us",
                "2026-07-14", "보관", "US", "보관 안내")));

        assertThat(new CuratedRegulationRetriever(catalog).retrieve("야외 체류", "BUSAN")).isEmpty();
    }
}
