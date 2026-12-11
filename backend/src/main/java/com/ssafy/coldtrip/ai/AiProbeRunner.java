package com.ssafy.coldtrip.ai;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@Profile("ai-probe")
public class AiProbeRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AiProbeRunner.class);

    private static final String SYSTEM_PROMPT = """
            You are checking ColdTrip's response format. Answer with a short reason in Korean.
            Use only the candidate places supplied in the request.
            When the input has no candidates, set status to NO_CANDIDATES and candidates to [].
            """;

    private static final String PROBE_PROMPT = """
            부산에서 야외 체류를 줄이고 싶어요.
            제공된 장소 후보: []
            """;

    private static final ProbeResponse FALLBACK = new ProbeResponse(
            ProbeStatus.FALLBACK, List.of(), "AI 안내를 표시할 수 없습니다. 기존 여행 계획을 유지해 주세요.");

    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;

    public AiProbeRunner(ChatClient.Builder chatClientBuilder, ObjectMapper objectMapper) {
        this.chatClient = chatClientBuilder.build();
        this.objectMapper = objectMapper;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("W10 AI probe response: {}", objectMapper.writeValueAsString(probe()));
    }

    ProbeResponse probe() {
        try {
            ProbeResponse response = chatClient.prompt()
                    .system(SYSTEM_PROMPT)
                    .user(PROBE_PROMPT)
                    .call()
                    .entity(ProbeResponse.class);
            if (response != null && response.status() == ProbeStatus.NO_CANDIDATES
                    && response.candidates() != null && response.candidates().isEmpty()
                    && response.reason() != null && !response.reason().isBlank()) {
                return response;
            }
            log.warn("W10 AI probe returned an unexpected response.");
        } catch (RuntimeException exception) {
            log.warn("W10 AI probe call failed ({}).", exception.getClass().getSimpleName());
        }
        return FALLBACK;
    }

    public enum ProbeStatus {
        NO_CANDIDATES,
        FALLBACK
    }

    public record Candidate(long placeId) {
    }

    public record ProbeResponse(ProbeStatus status, List<Candidate> candidates, String reason) {
    }
}
