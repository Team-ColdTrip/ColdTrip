package com.ssafy.coldtrip.news.service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 애플리케이션 준비와 분리된 뉴스 색인 복원 전용 실행기를 만든다. */
@Configuration
public class NewsIndexExecutorConfiguration {

    @Bean(name = "newsIndexRestoreExecutor", destroyMethod = "shutdown")
    public ExecutorService newsIndexRestoreExecutor() {
        return Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "news-index-restore");
            thread.setDaemon(true);
            return thread;
        });
    }
}
