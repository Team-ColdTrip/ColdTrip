package com.ssafy.coldtrip.community.service;

import com.ssafy.coldtrip.community.mapper.ReviewMapper;
import com.ssafy.coldtrip.place.service.PlaceAssessmentContext;
import com.ssafy.coldtrip.place.service.PlaceAssessmentNarrator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.support.TaskExecutorJobLauncher;
import org.springframework.batch.core.repository.support.ResourcelessJobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.batch.infrastructure.support.transaction.ResourcelessTransactionManager;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("ai-live & !portfolio")
public class ReviewSummaryBatch {
    private static final Logger log = LoggerFactory.getLogger(ReviewSummaryBatch.class);
    private static final int MAX_SUMMARY_LENGTH = 200;
    private final ReviewMapper mapper;
    private final PlaceAssessmentNarrator narrator;
    private final Job job;
    private final TaskExecutorJobLauncher launcher = new TaskExecutorJobLauncher();

    public ReviewSummaryBatch(ReviewMapper mapper, PlaceAssessmentNarrator narrator) throws Exception {
        this.mapper = mapper;
        this.narrator = narrator;
        // 뉴스 배치와 실행 메타데이터를 공유하지 않는다.
        var repository = new ResourcelessJobRepository();
        launcher.setJobRepository(repository);
        launcher.afterPropertiesSet();
        var step = new StepBuilder("summarizeChangedPlaces", repository)
                .tasklet((contribution, context) -> {
                    refresh();
                    return RepeatStatus.FINISHED;
                }, new ResourcelessTransactionManager()).build();
        job = new JobBuilder("reviewSummaryJob", repository).start(step).build();
    }

    @Scheduled(initialDelay = 15000, fixedDelay = 60000)
    public synchronized void run() throws Exception {
        launcher.run(job, new JobParametersBuilder().addLong("start", System.currentTimeMillis()).toJobParameters());
    }

    void refresh() {
        for (var row : mapper.pendingSummaries()) {
            try {
                List<String> snippets = mapper.recentContents(row.spotId(), 5).stream()
                        .map(text -> text.replaceAll("[^\\s@]+@[^\\s@]+|[0-9][0-9 -]{6,}[0-9]", "[가림]"))
                        .map(text -> text.substring(0, Math.min(text.length(), 200))).toList();
                if (snippets.isEmpty()) continue;
                var context = new PlaceAssessmentContext(row.title(), row.placeType(), row.total(),
                        row.warnings(), null, snippets);
                narrator.narrate(context).filter(result -> result.evidenceKeys() != null
                        && result.evidenceKeys().contains("REVIEWS"))
                        .map(result -> normalized(result.summary()))
                        .filter(text -> !text.isBlank() && text.length() < MAX_SUMMARY_LENGTH
                                && text.codePoints().noneMatch(Character::isDigit) && !text.contains("@"))
                        .ifPresent(text -> mapper.saveSummary(row.spotId(), row.revision(), text));
            } catch (RuntimeException failure) {
                log.warn("Review summary unavailable for spot {} ({})", row.spotId(), failure.getClass().getSimpleName());
            }
        }
    }

    private static String normalized(String summary) {
        if (summary == null || summary.isBlank()) {
            return "";
        }
        String text = summary.strip();
        if (text.codePointCount(0, text.length()) < MAX_SUMMARY_LENGTH) {
            return text;
        }
        int end = text.offsetByCodePoints(0, MAX_SUMMARY_LENGTH - 4);
        return text.substring(0, end).stripTrailing() + "...";
    }
}
