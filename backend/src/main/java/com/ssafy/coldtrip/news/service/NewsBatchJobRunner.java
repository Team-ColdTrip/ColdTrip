package com.ssafy.coldtrip.news.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class NewsBatchJobRunner {
    private static final Logger log = LoggerFactory.getLogger(NewsBatchJobRunner.class);
    private final JobLauncher launcher;
    private final Job job;

    public NewsBatchJobRunner(@Qualifier("newsJobLauncher") JobLauncher launcher, @Qualifier("travelNewsJob") Job job) {
        this.launcher = launcher;
        this.job = job;
    }

    public synchronized JobExecution run() {
        try {
            return launcher.run(job, new JobParametersBuilder()
                    .addLong("requestedAt", System.currentTimeMillis()).toJobParameters());
        } catch (JobExecutionException exception) {
            throw new IllegalStateException("여행 뉴스 배치를 실행할 수 없습니다.", exception);
        }
    }

    @Scheduled(cron = "0 0 */6 * * *", zone = "UTC")
    void runScheduled() {
        try {
            run();
        } catch (RuntimeException exception) {
            log.warn("Travel news batch failed: {}", exception.getClass().getSimpleName());
        }
    }
}
