package com.ssafy.coldtrip.news.service;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import com.ssafy.coldtrip.news.mapper.NewsMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** 재기동 직후 빈 뉴스 저장소를 채우고 DB 원문의 색인을 백그라운드에서 복원한다. */
@Component
public class StoredNewsIndexStartup {
    private static final Logger log = LoggerFactory.getLogger(StoredNewsIndexStartup.class);
    private final StoredNewsIndexer indexer;
    private final NewsCollector collector;
    private final NewsMapper news;
    private final Executor executor;

    public StoredNewsIndexStartup(StoredNewsIndexer indexer, NewsCollector collector, NewsMapper news,
            @Qualifier("newsIndexRestoreExecutor") Executor executor) {
        this.indexer = indexer;
        this.collector = collector;
        this.news = news;
        this.executor = executor;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void restoreOnStartup() {
        try {
            executor.execute(this::restoreStoredNews);
        } catch (RejectedExecutionException exception) {
            log.warn("Stored news startup work was not scheduled: executor is unavailable.");
        }
    }

    private void restoreStoredNews() {
        try {
            if (news.count() == 0) {
                log.info("Stored news is empty; collecting approved feeds for initial content.");
                NewsCollector.CollectionSummary collected = collector.collect();
                log.info("Initial travel news collection: stored={}, failedSources={}, indexFailed={}",
                        collected.totalStored(), collected.failedSources().size(), collected.indexFailed());
                return;
            }
            StoredNewsIndexer.IndexSummary summary = indexer.indexStored();
            if (summary.attempted()) {
                log.info("Stored news index restore: indexed={}, failed={}",
                        summary.indexed(), summary.failed());
            } else {
                log.info("Stored news index restore skipped: no vector indexer is active.");
            }
        } catch (RuntimeException exception) {
            // 수집·조회 오류가 발생하면 기록하고 서버는 준비 상태를 유지한다.
            log.warn("Stored news startup work failed: {}", exception.getClass().getSimpleName());
        }
    }
}
