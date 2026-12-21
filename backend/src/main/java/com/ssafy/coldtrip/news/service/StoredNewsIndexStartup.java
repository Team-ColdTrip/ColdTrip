package com.ssafy.coldtrip.news.service;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** 재기동 직후 DB 원문을 복원하되 외부 임베딩 대기가 서버 준비를 막지 않게 한다. */
@Component
public class StoredNewsIndexStartup {
    private static final Logger log = LoggerFactory.getLogger(StoredNewsIndexStartup.class);
    private final StoredNewsIndexer indexer;
    private final Executor executor;

    public StoredNewsIndexStartup(StoredNewsIndexer indexer,
            @Qualifier("newsIndexRestoreExecutor") Executor executor) {
        this.indexer = indexer;
        this.executor = executor;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void restoreOnStartup() {
        try {
            executor.execute(this::restoreStoredNews);
        } catch (RejectedExecutionException exception) {
            log.warn("Stored news index restore was not scheduled: executor is unavailable.");
        }
    }

    private void restoreStoredNews() {
        try {
            StoredNewsIndexer.IndexSummary summary = indexer.indexStored();
            if (summary.attempted()) {
                log.info("Stored news index restore: indexed={}, failed={}",
                        summary.indexed(), summary.failed());
            } else {
                log.info("Stored news index restore skipped: no vector indexer is active.");
            }
        } catch (RuntimeException exception) {
            // 원문 조회가 실패해도 서버는 준비 상태를 유지하고 다음 수집·재기동에서 다시 시도한다.
            log.warn("Stored news index restore failed: {}", exception.getClass().getSimpleName());
        }
    }
}
