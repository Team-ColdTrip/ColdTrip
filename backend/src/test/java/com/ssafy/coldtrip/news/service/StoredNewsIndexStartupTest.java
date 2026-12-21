package com.ssafy.coldtrip.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class StoredNewsIndexStartupTest {

    @Test
    void schedulesStoredNewsRestoreWithoutRunningItOnTheEventThread() {
        var indexer = mock(StoredNewsIndexer.class);
        var executor = mock(Executor.class);
        var startup = new StoredNewsIndexStartup(indexer, executor);

        startup.restoreOnStartup();

        var task = ArgumentCaptor.forClass(Runnable.class);
        verify(executor).execute(task.capture());
        verifyNoInteractions(indexer);
        task.getValue().run();
        verify(indexer).indexStored();
    }

    @Test
    void returnsWhileBackgroundEmbeddingIsStillWaiting() throws InterruptedException {
        var indexer = mock(StoredNewsIndexer.class);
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
            var startup = new StoredNewsIndexStartup(indexer, executor);

            startup.restoreOnStartup();

            assertThat(entered.await(1, TimeUnit.SECONDS)).isTrue();
            assertThat(worker.get()).isEqualTo("news-index-restore-test");
            assertThat(release.getCount()).isOne();
            release.countDown();
            assertThat(finished.await(1, TimeUnit.SECONDS)).isTrue();
            verify(indexer).indexStored();
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void containsRestoreFailuresAndRejectedScheduling() {
        var indexer = mock(StoredNewsIndexer.class);
        when(indexer.indexStored()).thenThrow(new IllegalStateException("database unavailable"));
        var startup = new StoredNewsIndexStartup(indexer, Runnable::run);

        assertThatCode(startup::restoreOnStartup).doesNotThrowAnyException();
        verify(indexer).indexStored();

        Executor unavailable = command -> {
            throw new RejectedExecutionException("stopping");
        };
        var stopping = new StoredNewsIndexStartup(indexer, unavailable);
        assertThatCode(stopping::restoreOnStartup).doesNotThrowAnyException();
    }
}
