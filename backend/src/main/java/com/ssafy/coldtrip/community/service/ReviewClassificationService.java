package com.ssafy.coldtrip.community.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import org.springframework.stereotype.Service;

@Service
public class ReviewClassificationService {
    private static final Set<String> ALLOWED_TAGS = Set.of(
            "냉장 보관", "현장 후기", "보안검색", "약국·수령", "숙소 냉장고", "야외 더위", "대기·혼잡", "냉매 주의");
    private final ReviewTagClassifier classifier;

    public ReviewClassificationService(ReviewTagClassifier classifier) {
        this.classifier = classifier;
    }

    public ReviewDto.Classification classify(String content) {
        ReviewDto.Classification rule = ruleBased(content);
        try {
            var ai = classifier.classify(content);
            if (ai.isEmpty() || !valid(ai.get())) {
                return rule;
            }
            LinkedHashSet<String> tags = new LinkedHashSet<>(rule.tags());
            tags.addAll(ai.get().tags());
            return new ReviewDto.Classification(List.copyOf(tags), rule.warning() || ai.get().warning(), "AI");
        } catch (RuntimeException exception) {
            return rule;
        }
    }

    private static boolean valid(ReviewDto.Classification result) {
        return result.tags() != null && !result.tags().isEmpty() && result.tags().size() <= 5
                && result.tags().stream().allMatch(ALLOWED_TAGS::contains);
    }

    private static ReviewDto.Classification ruleBased(String content) {
        String text = content == null ? "" : content;
        List<String> tags = new ArrayList<>();
        if (containsAny(text, "냉장", "냉장고", "보관")) tags.add("냉장 보관");
        if (containsAny(text, "보안", "검색대", "공항", "수하물")) tags.add("보안검색");
        if (containsAny(text, "약국", "처방", "수령", "약사")) tags.add("약국·수령");
        if (containsAny(text, "호텔", "객실", "프론트", "미니바")) tags.add("숙소 냉장고");
        if (containsAny(text, "야외", "더위", "햇볕", "시장", "덥")) tags.add("야외 더위");
        if (containsAny(text, "대기", "줄", "혼잡", "붐빔")) tags.add("대기·혼잡");
        if (containsAny(text, "아이스팩", "얼음", "냉매", "녹")) tags.add("냉매 주의");
        if (tags.isEmpty()) tags.add("현장 후기");
        boolean warning = containsAny(text, "위험", "주의", "거부", "거절", "지연", "문제", "꺼짐",
                "불가", "초과", "차가워", "차가워", "미지근", "녹아", "얼었", "얼음", "깨져", "주의해");
        return new ReviewDto.Classification(List.copyOf(tags.stream().distinct().limit(5).toList()), warning, "RULE");
    }

    private static boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) return true;
        }
        return false;
    }
}
