package com.ssafy.coldtrip.community;

import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import com.ssafy.coldtrip.community.mapper.ReviewMapper;
import com.ssafy.coldtrip.community.service.ReviewSummaryBatch;
import com.ssafy.coldtrip.news.service.StoredNewsIndexStartup;
import com.ssafy.coldtrip.place.service.PlaceAssessmentNarrator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@ActiveProfiles("ai-live")
@EnabledIfEnvironmentVariable(named = "COLDTRIP_REVIEW_LIVE_TEST", matches = "true")
@SpringBootTest
class ReviewSummaryLiveTest {
    @Autowired
    private PlaceAssessmentNarrator narrator;
    @MockitoBean
    private StoredNewsIndexStartup startup;

    @Test
    void summarizesSyntheticReviewsWithoutPublishing() throws Exception {
        var mapper = mock(ReviewMapper.class);
        when(mapper.pendingSummaries()).thenReturn(List.of(
                new ReviewDto.Pending(1, "가상 호텔", "HOTEL", 2, 0, "demo")));
        when(mapper.recentContents(1, 5)).thenReturn(List.of(
                "프런트에서 냉장고 위치를 안내받았어요.", "직원이 객실 냉장고 위치를 친절하게 알려줬어요."));
        new ReviewSummaryBatch(mapper, narrator).run();
        verify(mapper).saveSummary(eq(1L), eq("demo"), anyString());
    }
}
