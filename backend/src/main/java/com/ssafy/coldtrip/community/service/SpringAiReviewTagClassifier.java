package com.ssafy.coldtrip.community.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** ai-live에서만 후기 태그·주의 여부를 분류하고, 실패하면 규칙 기반 분류로 돌아간다. */
@Component
@Profile("ai-live")
public class SpringAiReviewTagClassifier implements ReviewTagClassifier {
    private static final List<String> ALLOWED_TAGS = List.of(
            "냉장 보관", "보안검색", "약국·수령", "숙소 냉장고", "야외 더위", "대기·혼잡", "냉매 주의");
    private static final String SYSTEM_PROMPT = """
            역할: ColdTrip 장소 후기를 보냉 여행 관점에서 분류한다.
            규칙:
            1. 제공된 content만 읽는다.
            2. tags에는 허용 태그 목록의 값만 넣는다.
            3. warning은 안전·보관·이동에 주의가 필요한 내용이면 true다.
            4. 응답은 {"tags":[],"warning":false} JSON 하나만 반환한다.
            """;
    private final ChatClient chatClient;
    private final ObjectMapper json;

    public SpringAiReviewTagClassifier(ChatClient.Builder builder, ObjectMapper json) {
        this.chatClient = builder.build();
        this.json = json;
    }

    @Override
    public Optional<ReviewDto.Classification> classify(String content) {
        var prompt = Map.of("content", content, "allowedTags", ALLOWED_TAGS);
        ReviewDto.Classification result = chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(json.writeValueAsString(prompt))
                .call()
                .entity(ReviewDto.Classification.class);
        return Optional.ofNullable(result);
    }
}
