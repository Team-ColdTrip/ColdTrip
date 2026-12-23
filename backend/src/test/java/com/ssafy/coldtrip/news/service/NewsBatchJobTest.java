package com.ssafy.coldtrip.news.service;

import com.ssafy.coldtrip.news.dto.NewsDto;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NewsBatchJobTest {
    @Test
    void portfolioOnlySummarizesDuringMonthlyRun() throws Exception {
        var config = new NewsBatchConfig();
        var repository = config.newsJobRepository();
        var localization = mock(NewsLocalizationService.class);
        var job = config.travelNewsJob(repository, config.batchTransactionManager(), mock(NewsCollector.class), localization);
        var runner = new NewsBatchJobRunner(config.newsJobLauncher(repository), job);
        runner.summaryCron = "0 0 9 1 * *";
        runner.run();
        runner.runScheduled();
        org.mockito.Mockito.verifyNoInteractions(localization);
        runner.summarizeMonthly();
        verify(localization).localizePending();
    }

    @Test
    void collectsAndLocalizesThroughOneBatchJob() throws Exception {
        var config = new NewsBatchConfig();
        var repository = config.newsJobRepository();
        var launcher = config.newsJobLauncher(repository);
        var collector = mock(NewsCollector.class);
        var localization = mock(NewsLocalizationService.class);
        var job = config.travelNewsJob(repository, config.batchTransactionManager(), collector, localization);

        var execution = new NewsBatchJobRunner(launcher, job).run();

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        verify(collector).scheduledCollect();
        verify(localization).localizePending();
    }

    @Test
    void storesOnlyActualKoreanSummaryAndContinuesAfterContentFailure() {
        var mapper = mock(com.ssafy.coldtrip.news.mapper.NewsMapper.class);
        var content = mock(com.ssafy.coldtrip.news.client.GovUkNewsContentClient.class);
        var summarizer = mock(NewsSummarizer.class);
        var first = new NewsDto.Item(1, "TOKYO", "Japan", "https://www.gov.uk/foreign-travel-advice/japan",
                "GOV.UK", LocalDateTime.now(), LocalDateTime.now());
        var second = new NewsDto.Item(2, "PARIS", "France", "https://www.gov.uk/foreign-travel-advice/france",
                "GOV.UK", LocalDateTime.now(), LocalDateTime.now());
        when(mapper.findPendingSummary(10)).thenReturn(java.util.List.of(first, second));
        when(content.read(first)).thenReturn("Earthquake guidance");
        when(summarizer.summarize(first, "Earthquake guidance"))
                .thenReturn(java.util.Optional.of(new LocalizedNews("일본 여행 규정", "최신 지진 안내를 확인하세요.")));
        when(mapper.updateLocalized(1, "일본 여행 규정", "최신 지진 안내를 확인하세요.")).thenReturn(1);
        when(content.read(second)).thenThrow(new IllegalStateException("unavailable"));
        var service = new NewsLocalizationService(mapper, content, summarizer);

        assertThat(service.localizePending()).isEqualTo(1);
        verify(mapper).updateLocalized(1, "일본 여행 규정", "최신 지진 안내를 확인하세요.");
    }
}
