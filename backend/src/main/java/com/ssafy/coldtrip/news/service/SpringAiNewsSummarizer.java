package com.ssafy.coldtrip.news.service;

import java.util.Map;
import java.util.Optional;

import com.ssafy.coldtrip.news.dto.NewsDto;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@Profile("ai-live")
public class SpringAiNewsSummarizer implements NewsSummarizer {
    private static final String PROMPT = """
            역할: 공식 여행 규정 기사를 한국어로 간단히 안내한다.
            규칙:
            1. 제공한 sourceTitle과 articleText의 사실만 사용한다.
            2. titleKo는 간결한 한국어 제목, summaryKo는 최신 변경과 여행자 영향을 2~3문장으로 쓴다.
            3. 새로운 사실·수치·지역·의료 조언을 만들지 않는다.
            4. 응답은 {"titleKo":"","summaryKo":""} JSON 하나만 반환한다.
            """;
    private final ChatClient chatClient;
    private final ObjectMapper json;

    public SpringAiNewsSummarizer(ChatClient.Builder builder, ObjectMapper json) {
        this.chatClient = builder.build();
        this.json = json;
    }

    @Override
    public Optional<LocalizedNews> summarize(NewsDto.Item item, String content) {
        LocalizedNews result = chatClient.prompt().system(PROMPT)
                .user(json.writeValueAsString(Map.of("sourceTitle", item.title(), "articleText", content)))
                .call().entity(LocalizedNews.class);
        if (result == null || !valid(result.titleKo(), 120) || !valid(result.summaryKo(), 600)) {
            return Optional.empty();
        }
        return Optional.of(new LocalizedNews(result.titleKo().strip(), result.summaryKo().strip()));
    }

    private static boolean valid(String text, int maxLength) {
        return text != null && !text.isBlank() && text.length() <= maxLength
                && text.codePoints().anyMatch(character -> character >= 0xAC00 && character <= 0xD7A3);
    }
}
