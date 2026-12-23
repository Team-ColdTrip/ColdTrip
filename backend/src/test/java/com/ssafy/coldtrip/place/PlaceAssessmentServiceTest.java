package com.ssafy.coldtrip.place;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.coldtrip.place.dto.PlaceAssessment;
import com.ssafy.coldtrip.place.dto.PlaceDetail;
import com.ssafy.coldtrip.place.mapper.PlaceMapper;
import com.ssafy.coldtrip.place.service.PlaceAssessmentContext;
import com.ssafy.coldtrip.place.service.PlaceAssessmentNarration;
import com.ssafy.coldtrip.place.service.PlaceAssessmentService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PlaceAssessmentServiceTest {
    private final PlaceMapper.PlaceRow row = new PlaceMapper.PlaceRow(7, "REVIEW_PRESET", "tyo-ginza-clinic", "TOKYO",
            "긴자 메디컬 내과·클리닉", "PICKUP", "REVIEW_ONLY", 35.68, 139.76, "도쿄 주오구 긴자 4초메", null);
    private final PlaceDetail.ReviewStats stats = new PlaceDetail.ReviewStats(2, 1, 4.5);

    @Test
    void passesRecentReviewsToNarratorAndReturnsAiAssessment() {
        List<PlaceAssessmentContext> contexts = new ArrayList<>();
        PlaceAssessmentService service = new PlaceAssessmentService(context -> {
            contexts.add(context);
            return Optional.of(new PlaceAssessmentNarration("현장 후기 요약", "방문자 후기에 따르면 냉장 보관이 무난합니다.",
                    List.of("TYPE", "REVIEWS", "WARNINGS")));
        });

        PlaceAssessment assessment = service.assess(row, stats,
                Arrays.asList("  냉장고 문 쪽에 보관했어요  ", "", "   ", null));

        assertThat(assessment.source()).isEqualTo("AI");
        assertThat(assessment.headline()).isEqualTo("현장 후기 요약");
        assertThat(assessment.summary()).isEqualTo("방문자 후기에 따르면 냉장 보관이 무난합니다.");
        assertThat(assessment.evidence()).containsExactly("장소 유형: 병원·약국", "등록된 후기 2건", "주의 제보 1건");
        assertThat(contexts).hasSize(1);
        assertThat(contexts.get(0).reviews()).containsExactly("냉장고 문 쪽에 보관했어요");
        assertThat(contexts.get(0).reviewCount()).isEqualTo(2);
        assertThat(contexts.get(0).warningCount()).isEqualTo(1);
    }

    @Test
    void limitsReviewCountAndLengthForPromptBudget() {
        List<PlaceAssessmentContext> contexts = new ArrayList<>();
        PlaceAssessmentService service = new PlaceAssessmentService(context -> {
            contexts.add(context);
            return Optional.of(new PlaceAssessmentNarration("요약", "후기 요약", List.of("REVIEWS")));
        });
        List<String> reviews = new ArrayList<>();
        reviews.add("가".repeat(260));
        for (int index = 1; index < 8; index++) {
            reviews.add("후기 " + index);
        }

        service.assess(row, stats, reviews);

        List<String> sent = contexts.get(0).reviews();
        assertThat(sent).hasSize(5);
        assertThat(sent.get(0)).hasSize(200);
        assertThat(sent.get(1)).isEqualTo("후기 1");
    }

    @Test
    void treatsMissingReviewsAsEmptyList() {
        List<PlaceAssessmentContext> contexts = new ArrayList<>();
        PlaceAssessmentService service = new PlaceAssessmentService(context -> {
            contexts.add(context);
            return Optional.of(new PlaceAssessmentNarration("요약", "후기 요약", List.of("REVIEWS")));
        });

        service.assess(row, stats, null);

        assertThat(contexts.get(0).reviews()).isEmpty();
    }

    @Test
    void fallsBackToRuleWhenNarrationContainsDigits() {
        PlaceAssessmentService service = new PlaceAssessmentService(context ->
                Optional.of(new PlaceAssessmentNarration("후기 2건 요약", "숫자 3개 포함", List.of("REVIEWS"))));

        PlaceAssessment assessment = service.assess(row, stats, List.of("후기"));

        assertThat(assessment.source()).isEqualTo("RULE");
        assertThat(assessment.headline()).isEqualTo("현장 주의 제보 확인 필요");
    }

    @Test
    void keepsLongSummaryWithoutTruncation() {
        String summary = "가".repeat(200);
        PlaceAssessmentService service = new PlaceAssessmentService(context ->
                Optional.of(new PlaceAssessmentNarration("후기 요약", summary, List.of("REVIEWS"))));

        PlaceAssessment assessment = service.assess(row, stats, List.of("후기"));

        assertThat(assessment.source()).isEqualTo("AI");
        assertThat(assessment.summary()).isEqualTo(summary);
    }

    @Test
    void fallsBackToRuleWhenNarratorFailsOrIsDisabled() {
        PlaceAssessmentService failing = new PlaceAssessmentService(context -> {
            throw new IllegalStateException("timeout");
        });
        PlaceAssessmentService disabled = new PlaceAssessmentService(context -> Optional.empty());

        assertThat(failing.assess(row, stats, List.of("후기")).source()).isEqualTo("RULE");
        assertThat(disabled.assess(row, stats, List.of("후기")).source()).isEqualTo("RULE");
    }
}
