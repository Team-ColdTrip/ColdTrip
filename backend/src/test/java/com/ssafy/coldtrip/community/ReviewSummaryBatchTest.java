package com.ssafy.coldtrip.community;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import com.ssafy.coldtrip.community.mapper.ReviewMapper;
import com.ssafy.coldtrip.community.service.ReviewSummaryBatch;
import com.ssafy.coldtrip.place.service.PlaceAssessmentNarration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.anyLong;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReviewSummaryBatchTest {
    @Test
    void runsBatchAndStoresOnlyGroundedSummaries() throws Exception {
        var mapper = mock(ReviewMapper.class);
        when(mapper.pendingSummaries()).thenReturn(List.of(
                new ReviewDto.Pending(1, "역", "TRANSPORT", 3, 0, "v1"),
                new ReviewDto.Pending(2, "숙소", "HOTEL", 3, 0, "v2")));
        when(mapper.recentContents(anyLong(), eq(5))).thenReturn(List.of("이동이 편리했어요"));
        var batch = new ReviewSummaryBatch(mapper, context -> Optional.of(
                new PlaceAssessmentNarration("방문", "이동이 편리하다는 후기입니다.",
                        List.of("역".equals(context.title()) ? "REVIEWS" : "TYPE"))));
        batch.run();
        verify(mapper).saveSummary(1, "v1", "이동이 편리하다는 후기입니다.");
        verify(mapper, never()).saveSummary(eq(2L), anyString(), anyString());
    }

    @Test
    void storesTruncatedSummaryWhenModelReachesTwoHundredCharacters() throws Exception {
        var mapper = mock(ReviewMapper.class);
        when(mapper.pendingSummaries()).thenReturn(List.of(
                new ReviewDto.Pending(1, "역", "TRANSPORT", 3, 0, "v1")));
        when(mapper.recentContents(anyLong(), eq(5))).thenReturn(List.of("이동이 편리했어요"));
        var batch = new ReviewSummaryBatch(mapper, context -> Optional.of(
                new PlaceAssessmentNarration("요약", "가".repeat(200), List.of("REVIEWS"))));

        batch.run();

        verify(mapper).saveSummary(eq(1L), eq("v1"), argThat(text -> text.length() == 199 && text.endsWith("...")));
    }
}
