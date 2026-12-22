package com.ssafy.coldtrip.ai.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** ai-live 프로필에서만 호출되며 Java 계산과 검색된 출처 밖의 판단은 하지 않는다. */
@Component
@Profile("ai-live")
public class SpringAiReportNarrator implements ReportNarrator {
    private static final String DIAGNOSIS_PROMPT = """
            역할: ColdTrip 여행 안전 리포트의 AI 여정 진단을 쓴다.
            규칙:
            1. 제공된 javaFacts와 sources만 사용한다.
            2. 숫자는 javaFacts와 sources에 있는 값만 그대로 쓴다. 새 수치를 만들지 않는다.
            3. 의학적 진단이나 처방을 하지 않는다.
            4. 3문장 이내의 쉬운 한국어로 쓴다.
            5. 응답은 {"diagnosis":"","sourceIds":[]} JSON 하나만 반환한다.
            6. 실제로 사용한 sources의 id를 sourceIds에 1개 이상 넣는다. sources가 비어 있으면 빈 배열로 둔다.
            """;
    private static final String ANSWER_PROMPT = """
            역할: ColdTrip 여행 안전 리포트에서 사용자의 질문에 답한다.
            규칙:
            1. 제공된 javaFacts와 sources만 사용한다.
            2. 숫자는 javaFacts와 sources에 있는 값만 그대로 쓴다. 새 수치를 만들지 않는다.
            3. 의학적 진단이나 처방을 하지 않는다.
            4. 4문장 이내의 쉬운 한국어로 쓴다.
            5. 응답은 {"answer":"","sourceIds":[]} JSON 하나만 반환한다.
            6. 실제로 사용한 sources의 id를 sourceIds에 1개 이상 넣는다. sources가 비어 있으면 빈 배열로 둔다.
            """;
    private final ChatClient chatClient;
    private final ObjectMapper json;

    public SpringAiReportNarrator(ChatClient.Builder builder, ObjectMapper json) {
        this.chatClient = builder.build();
        this.json = json;
    }

    @Override
    public Optional<ReportNarration> diagnose(ReportNarrationContext context) {
        var prompt = payload(context.facts(), context.sources());
        ReportNarration narration = chatClient.prompt()
                .system(DIAGNOSIS_PROMPT)
                .user(json.writeValueAsString(prompt))
                .call()
                .entity(ReportNarration.class);
        return Optional.ofNullable(narration);
    }

    @Override
    public Optional<ReportAnswer> answer(ReportQuestionContext context) {
        var prompt = payload(context.facts(), context.sources());
        prompt.put("question", context.question());
        ReportAnswer answer = chatClient.prompt()
                .system(ANSWER_PROMPT)
                .user(json.writeValueAsString(prompt))
                .call()
                .entity(ReportAnswer.class);
        return Optional.ofNullable(answer);
    }

    /** 모델이 원시 소수를 그대로 인용하지 않도록 표시 정밀도(소수 1자리)로 넘긴다. */
    private static Map<String, Object> factsPayload(ReportFacts facts) {
        var map = new LinkedHashMap<String, Object>();
        map.put("cityCode", facts.cityCode());
        map.put("cityName", facts.cityName());
        map.put("mode", facts.mode());
        map.put("medicine", facts.medicineName());
        map.put("opened", facts.opened());
        map.put("quantity", facts.quantity());
        map.put("cooler", facts.coolerName());
        map.put("verdict", facts.verdict());
        map.put("minTempC", round1(facts.minTempC()));
        map.put("maxTempC", round1(facts.maxTempC()));
        map.put("airportMarginMin", facts.airportMarginMin());
        map.put("freezeRisk", facts.freezeRisk());
        map.put("heatRisk", facts.heatRisk());
        map.put("customsApplicable", facts.customsApplicable());
        map.put("customsCompliant", facts.customsCompliant());
        map.put("degradedMode", facts.degradedMode());
        map.put("totalMinutes", facts.totalMinutes());
        map.put("above8Minutes", facts.above8Minutes());
        map.put("freezeMinutes", facts.freezeMinutes());
        return map;
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
    private static Map<String, Object> payload(ReportFacts facts, List<RegulationSource> sources) {
        var payload = new LinkedHashMap<String, Object>();
        payload.put("javaFacts", factsPayload(facts));
        payload.put("sources", sources.stream().map(source -> {
            var item = new LinkedHashMap<String, Object>();
            item.put("id", Objects.toString(source.id(), ""));
            item.put("title", Objects.toString(source.title(), ""));
            item.put("type", Objects.toString(source.type(), ""));
            item.put("region", Objects.toString(source.region(), ""));
            item.put("excerpt", Objects.toString(source.excerpt(), ""));
            return item;
        }).toList());
        return payload;
    }
}
