package com.ssafy.coldtrip.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

class StoredNewsIndexStartupTest {

    @Test
    void restoresStoredNewsAsSoonAsTheApplicationIsReady() {
        var indexer = mock(StoredNewsIndexer.class);
        var expected = new StoredNewsIndexer.IndexSummary(3, 1);
        when(indexer.indexStored()).thenReturn(expected);

        var result = new StoredNewsIndexStartup(indexer).restoreOnStartup();

        verify(indexer).indexStored();
        assertThat(result).isEqualTo(expected);
        assertThat(result.attempted()).isTrue();
    }
}
