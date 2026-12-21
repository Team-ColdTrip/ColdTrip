package com.ssafy.coldtrip.place.service;

import java.util.Map;
import java.util.Optional;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** ai-live 프로필에서만 장소 평가 문장을 생성하고, 수치·판정은 Java 근거에 맡긴다. */
@Component
@Profile("ai-live")
public class SpringAiPlaceAssessmentNarrator implements PlaceAssessmentNarrator {
    private static final String SYSTEM_PROMPT = """
            역할: ColdTrip 장소의 보냉·약 보관 관점 평가를 설명한다.
            규칙:
            1. 제공된 장소 유형과 후기 통계만 사용한다.
            2. headline과 summary에는 숫자를 쓰지 않는다.
            3. evidenceKeys에는 TYPE, REVIEWS, WARNINGS, RATING 중 제공된 키만 넣는다.
            4. 응답은 {"headline":"","summary":"","evidenceKeys":[]} JSON 하나만 반환한다.
            """;
    private final ChatClient chatClient;
    private final ObjectMapper json;

    public SpringAiPlaceAssessmentNarrator(ChatClient.Builder builder, ObjectMapper json) {
        this.chatClient = builder.build();
        this.json = json;
    }

    @Override
    public Optional<PlaceAssessmentNarration> narrate(PlaceAssessmentContext context) {
        var prompt = Map.of(
                "title", context.title(),
                "placeType", context.placeType(),
                "reviewCount", context.reviewCount(),
                "warningCount", context.warningCount(),
                "averageRating", context.averageRating() == null ? "없음" : context.averageRating());
        PlaceAssessmentNarration narration = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(json.writeValueAsString(prompt))
                .call()
                .entity(PlaceAssessmentNarration.class);
        return Optional.ofNullable(narration);
    }
}
