package com.ssafy.coldtrip.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import com.ssafy.coldtrip.news.mapper.NewsMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class StoredNewsIndexStartupTest {

    @Test
    void schedulesStoredNewsRestoreWithoutRunningItOnTheEventThread() {
        var indexer = mock(StoredNewsIndexer.class);
        var collector = mock(NewsCollector.class);
        var news = mock(NewsMapper.class);
        when(news.count()).thenReturn(3L);
        var executor = mock(Executor.class);
        var startup = new StoredNewsIndexStartup(indexer, collector, news, executor);

        startup.restoreOnStartup();

        var task = ArgumentCaptor.forClass(Runnable.class);
        verify(executor).execute(task.capture());
        verifyNoInteractions(indexer, collector);
        task.getValue().run();
        verify(indexer).indexStored();
        verifyNoInteractions(collector);
    }

    @Test
    void returnsWhileBackgroundEmbeddingIsStillWaiting() throws InterruptedException {
        var indexer = mock(StoredNewsIndexer.class);
        var collector = mock(NewsCollector.class);
        var news = mock(NewsMapper.class);
        when(news.count()).thenReturn(3L);
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var finished = new CountDownLatch(1);
        var worker = new AtomicReference<String>();
        var expected = new StoredNewsIndexer.IndexSummary(3, 1);
        when(indexer.indexStored()).thenAnswer(invocation -> {
            worker.set(Thread.currentThread().getName());
            entered.countDown();
            try {
                release.await(2, TimeUnit.SECONDS);
                return expected;
            } finally {
                finished.countDown();
            }
        });
        ExecutorService executor = Executors.newSingleThreadExecutor(runnable ->
                new Thread(runnable, "news-index-restore-test"));
        try {
            var startup = new StoredNewsIndexStartup(indexer, collector, news, executor);

            startup.restoreOnStartup();

            assertThat(entered.await(1, TimeUnit.SECONDS)).isTrue();
            assertThat(worker.get()).isEqualTo("news-index-restore-test");
            assertThat(release.getCount()).isOne();
            release.countDown();
            assertThat(finished.await(1, TimeUnit.SECONDS)).isTrue();
            verify(indexer).indexStored();
            verifyNoInteractions(collector);
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void collectsApprovedFeedsWhenStoredNewsIsEmpty() {
        var indexer = mock(StoredNewsIndexer.class);
        var collector = mock(NewsCollector.class);
        var news = mock(NewsMapper.class);
        when(news.count()).thenReturn(0L);
        when(collector.collect()).thenReturn(new NewsCollector.CollectionSummary(
                1, 20, 20, List.of(), 20, 0, 0, false));
        var startup = new StoredNewsIndexStartup(indexer, collector, news, Runnable::run);

        startup.restoreOnStartup();

        verify(collector).collect();
        verifyNoInteractions(indexer);
    }

    @Test
    void containsRestoreFailuresAndRejectedScheduling() {
        var indexer = mock(StoredNewsIndexer.class);
        var collector = mock(NewsCollector.class);
        var news = mock(NewsMapper.class);
        when(news.count()).thenReturn(3L);
        when(indexer.indexStored()).thenThrow(new IllegalStateException("database unavailable"));
        var startup = new StoredNewsIndexStartup(indexer, collector, news, Runnable::run);

        assertThatCode(startup::restoreOnStartup).doesNotThrowAnyException();
        verify(indexer).indexStored();

        Executor unavailable = command -> {
            throw new RejectedExecutionException("stopping");
        };
        var stopping = new StoredNewsIndexStartup(indexer, collector, news, unavailable);
        assertThatCode(stopping::restoreOnStartup).doesNotThrowAnyException();
    }

    @Test
    void containsInitialCollectionFailures() {
        var indexer = mock(StoredNewsIndexer.class);
        var collector = mock(NewsCollector.class);
        var news = mock(NewsMapper.class);
        when(news.count()).thenReturn(0L);
        when(collector.collect()).thenThrow(new IllegalStateException("feed unavailable"));
        var startup = new StoredNewsIndexStartup(indexer, collector, news, Runnable::run);

        assertThatCode(startup::restoreOnStartup).doesNotThrowAnyException();
        verify(collector).collect();
        verifyNoInteractions(indexer);
    }
}
