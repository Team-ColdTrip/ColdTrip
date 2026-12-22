package com.ssafy.coldtrip.community;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import com.ssafy.coldtrip.community.service.DisabledReviewTagClassifier;
import com.ssafy.coldtrip.community.service.ReviewClassificationService;
import org.junit.jupiter.api.Test;

class ReviewClassificationServiceTest {
    private final ReviewClassificationService service = new ReviewClassificationService(new DisabledReviewTagClassifier());

    @Test
    void extractsTagsAndWarningFromReviewText() {
        ReviewDto.Classification result = service.classify("호텔 객실 냉장고가 너무 차가워서 주의가 필요해요");
        assertThat(result.tags()).contains("냉장 보관", "숙소 냉장고");
        assertThat(result.warning()).isTrue();
        assertThat(result.source()).isEqualTo("RULE");
    }

    @Test
    void keepsUnknownReviewReadableWithDefaultTag() {
        ReviewDto.Classification result = service.classify("친절했어요");
        assertThat(result.tags()).containsExactly("현장 후기");
        assertThat(result.warning()).isFalse();
    }
}
