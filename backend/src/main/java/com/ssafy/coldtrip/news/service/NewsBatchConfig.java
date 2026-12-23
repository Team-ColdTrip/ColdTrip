package com.ssafy.coldtrip.news.service;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.launch.support.TaskExecutorJobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.repository.support.ResourcelessJobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.batch.infrastructure.support.transaction.ResourcelessTransactionManager;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/** 외부 뉴스 수집을 하나의 Spring Batch Job으로 실행한다. 기사 원문 외의 배치 메타데이터는 저장하지 않는다. */
@Configuration
public class NewsBatchConfig {

    @Bean
    JobRepository newsJobRepository() {
        return new ResourcelessJobRepository();
    }

    @Bean(name = "batchTransactionManager")
    PlatformTransactionManager batchTransactionManager() {
        return new ResourcelessTransactionManager();
    }

    @Bean
    JobLauncher newsJobLauncher(JobRepository newsJobRepository) throws Exception {
        var launcher = new TaskExecutorJobLauncher();
        launcher.setJobRepository(newsJobRepository);
        launcher.afterPropertiesSet();
        return launcher;
    }

    @Bean(name = "travelNewsJob")
    Job travelNewsJob(JobRepository newsJobRepository,
            @Qualifier("batchTransactionManager") PlatformTransactionManager transactionManager,
            NewsCollector collector, NewsLocalizationService localization) {
        var collect = new StepBuilder("collectTravelNews", newsJobRepository)
                .tasklet((contribution, chunkContext) -> {
                    if ("true".equals(chunkContext.getStepContext().getJobParameters().get("collect"))) {
                        collector.scheduledCollect();
                    }
                    return RepeatStatus.FINISHED;
                }, transactionManager).build();
        var localize = new StepBuilder("localizeTravelNews", newsJobRepository)
                .tasklet((contribution, chunkContext) -> {
                    if ("true".equals(chunkContext.getStepContext().getJobParameters().get("summarize"))) {
                        localization.localizePending();
                    }
                    return RepeatStatus.FINISHED;
                }, transactionManager).build();
        return new JobBuilder("travelNewsJob", newsJobRepository).start(collect).next(localize).build();
    }
}
