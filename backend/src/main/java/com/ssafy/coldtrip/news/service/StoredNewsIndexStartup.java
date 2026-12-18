package com.ssafy.coldtrip.news.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** 다음 수집 주기까지 기다리지 않고 재기동 직후 DB 원문을 벡터 저장소에 복원한다. */
@Component
public class StoredNewsIndexStartup {
    private static final Logger log = LoggerFactory.getLogger(StoredNewsIndexStartup.class);
    private final StoredNewsIndexer indexer;

    public StoredNewsIndexStartup(StoredNewsIndexer indexer) {
        this.indexer = indexer;
    }

    @EventListener(ApplicationReadyEvent.class)
    public StoredNewsIndexer.IndexSummary restoreOnStartup() {
        StoredNewsIndexer.IndexSummary summary = indexer.indexStored();
        if (summary.attempted()) {
            log.info("Stored news index restore: indexed={}, failed={}",
                    summary.indexed(), summary.failed());
        } else {
            log.info("Stored news index restore skipped: no vector indexer is active.");
        }
        return summary;
    }
}
