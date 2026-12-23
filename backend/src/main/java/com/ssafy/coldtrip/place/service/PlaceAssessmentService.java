package com.ssafy.coldtrip.place.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.ssafy.coldtrip.place.dto.PlaceAssessment;
import com.ssafy.coldtrip.place.dto.PlaceDetail;
import com.ssafy.coldtrip.place.mapper.PlaceMapper;
import org.springframework.stereotype.Service;

@Service
public class PlaceAssessmentService {
    private static final Set<String> ALLOWED_EVIDENCE = Set.of("TYPE", "REVIEWS", "WARNINGS", "RATING");
    private static final int MAX_REVIEWS = 5;
    private static final int MAX_REVIEW_LENGTH = 200;
    private static final int MAX_SUMMARY_LENGTH = 200;
    private final PlaceAssessmentNarrator narrator;

    public PlaceAssessmentService(PlaceAssessmentNarrator narrator) {
        this.narrator = narrator;
    }

    public PlaceAssessment assess(PlaceMapper.PlaceRow place, PlaceDetail.ReviewStats stats, List<String> reviews) {
        PlaceAssessment fallback = ruleBased(place, stats);
        try {
            var narration = narrator.narrate(new PlaceAssessmentContext(place.title(), place.placeType(),
                    stats.count(), stats.warningCount(), stats.averageRating(), reviewSnippets(reviews)));
            if (narration.isEmpty()) {
                return fallback;
            }
            var normalized = normalized(narration.get());
            if (!valid(normalized)) {
                return fallback;
            }
            return new PlaceAssessment(fallback.level(), normalized.headline().strip(),
                    normalized.summary().strip(), evidence(normalized.evidenceKeys(), place, stats), "AI");
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    private static PlaceAssessmentNarration normalized(PlaceAssessmentNarration narration) {
        if (narration.summary() == null || narration.summary().isBlank()) {
            return narration;
        }
        String summary = narration.summary().strip();
        if (summary.codePointCount(0, summary.length()) < MAX_SUMMARY_LENGTH) {
            return new PlaceAssessmentNarration(narration.headline(), summary, narration.evidenceKeys());
        }
        int end = summary.offsetByCodePoints(0, MAX_SUMMARY_LENGTH - 4);
        String clipped = summary.substring(0, end).stripTrailing() + "...";
        return new PlaceAssessmentNarration(narration.headline(), clipped, narration.evidenceKeys());
    }

    /** 모델 프롬프트에 넣을 최근 후기 본문을 정리한다. 개수·길이를 제한해 요청 크기를 예측 가능하게 유지한다. */
    private static List<String> reviewSnippets(List<String> reviews) {
        if (reviews == null) return List.of();
        return reviews.stream()
                .filter(Objects::nonNull)
                .map(String::strip)
                .filter(text -> !text.isEmpty())
                .limit(MAX_REVIEWS)
                .map(PlaceAssessmentService::clip)
                .toList();
    }

    private static String clip(String text) {
        if (text.codePointCount(0, text.length()) <= MAX_REVIEW_LENGTH) return text;
        return text.substring(0, text.offsetByCodePoints(0, MAX_REVIEW_LENGTH));
    }

    static PlaceAssessment ruleBased(PlaceMapper.PlaceRow place, PlaceDetail.ReviewStats stats) {
        String level;
        String headline;
        String summary;
        if (stats.warningCount() > 0) {
            level = "CAUTION";
            headline = "현장 주의 제보 확인 필요";
            summary = "최근 후기에 보관 환경이나 이동 중 주의할 점이 있었어요. 방문 전 시설에 약 보관 방법을 확인해 주세요.";
        } else if (stats.count() > 0) {
            level = "GOOD";
            headline = "여행자 후기로 확인된 장소";
            summary = "등록된 현장 후기가 있어요. 후기 내용과 방문 조건을 함께 확인해 주세요.";
        } else {
            level = "UNKNOWN";
            headline = "방문 전 확인 추천";
            summary = "아직 등록된 후기가 없어요. 보관 가능 여부와 이용 조건을 방문 전에 확인해 주세요.";
        }
        return new PlaceAssessment(level, headline, summary, evidence(List.of("TYPE", "REVIEWS", "WARNINGS", "RATING"),
                place, stats), "RULE");
    }

    private static boolean valid(PlaceAssessmentNarration narration) {
        if (narration.headline() == null || narration.summary() == null || narration.evidenceKeys() == null
                || narration.headline().isBlank() || narration.summary().isBlank()
                || narration.headline().length() > 80 || narration.summary().length() >= MAX_SUMMARY_LENGTH
                || narration.headline().codePoints().anyMatch(Character::isDigit)
                || narration.summary().codePoints().anyMatch(Character::isDigit)) {
            return false;
        }
        return !narration.evidenceKeys().isEmpty() && narration.evidenceKeys().stream().allMatch(ALLOWED_EVIDENCE::contains);
    }

    private static List<String> evidence(List<String> keys, PlaceMapper.PlaceRow place, PlaceDetail.ReviewStats stats) {
        List<String> evidence = new ArrayList<>();
        Set<String> unique = new HashSet<>(keys);
        if (unique.contains("TYPE")) evidence.add("장소 유형: " + typeLabel(place.placeType()));
        if (unique.contains("REVIEWS")) evidence.add("등록된 후기 " + stats.count() + "건");
        if (unique.contains("WARNINGS")) evidence.add("주의 제보 " + stats.warningCount() + "건");
        if (unique.contains("RATING") && stats.averageRating() != null) {
            evidence.add("평균 별점 " + String.format(java.util.Locale.ROOT, "%.1f", stats.averageRating()) + "점");
        }
        return List.copyOf(evidence);
    }

    private static String typeLabel(String placeType) {
        if (placeType == null) return "기타 장소";
        return switch (placeType.toUpperCase(java.util.Locale.ROOT)) {
            case "AIRPORT" -> "공항·허브";
            case "HOTEL", "STAY" -> "숙소";
            case "PICKUP", "MEDICAL" -> "병원·약국";
            case "ATTRACTION", "OUTDOOR" -> "관광·야외";
            default -> "기타 장소";
        };
    }
}
