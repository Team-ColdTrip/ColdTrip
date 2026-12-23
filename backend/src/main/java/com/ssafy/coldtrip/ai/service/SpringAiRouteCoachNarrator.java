package com.ssafy.coldtrip.ai.service;

import java.util.Map;
import java.util.Optional;

import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** ai-live 프로필에서만 호출되며 장소·수치·규정 판정 권한은 갖지 않는다. */
@Component
@Profile("ai-live")
public class SpringAiRouteCoachNarrator implements RouteCoachNarrator {
    private static final String SYSTEM_PROMPT = """
            역할: ColdTrip 여행 동선과 보냉 대안을 설명한다.
            규칙:
            1. 제공된 selectedPlaceId와 sources만 사용한다.
            2. reason은 공백 포함 100자 미만이며 숫자, 온도, 시간, 금액, 판정 수치를 쓰지 않는다.
            3. Java가 계산한 변경 전후 차이를 쉬운 한국어 한두 문장으로 설명한다.
            4. sourceIds에는 제공된 출처 ID만 넣는다.
            5. 응답은 {"placeId":0,"sourceIds":[],"reason":""} JSON 하나만 반환한다.
            """;
    private final ChatClient chatClient;
    private final ObjectMapper json;

    public SpringAiRouteCoachNarrator(ChatClient.Builder builder, ObjectMapper json) {
        this.chatClient = builder.build();
        this.json = json;
    }

    @Override
    public Optional<RouteCoachNarration> explain(NarrationContext context) {
        var prompt = Map.of(
                "question", context.question(),
                "selectedPlaceId", context.selected().placeId(),
                "selectedTitle", context.selected().title(),
                "before", summary(context.comparison().before()),
                "after", summary(context.comparison()),
                "sources", context.sources().stream().map(source -> Map.of(
                        "id", source.id(), "title", source.title(), "excerpt", source.excerpt())).toList());
        RouteCoachNarration narration = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(json.writeValueAsString(prompt))
                .call()
                .entity(RouteCoachNarration.class);
        return Optional.ofNullable(narration);
    }

    private static Map<String, Object> summary(SimulationResponse response) {
        if (response == null) {
            return Map.of();
        }
        return Map.of(
                "verdict", response.verdict(),
                "airportRisk", response.airportRisk() == null ? "NOT_APPLICABLE" : response.airportRisk().name(),
                "freezeRisk", response.freezeRisk(),
                "heatRisk", response.heatRisk(),
                "customsCompliant", response.customsCompliant(),
                "degradedMode", response.degradedMode());
    }
}
