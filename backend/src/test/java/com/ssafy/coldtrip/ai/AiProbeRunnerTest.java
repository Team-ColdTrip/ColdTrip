package com.ssafy.coldtrip.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.http.HttpTimeoutException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import tools.jackson.databind.json.JsonMapper;

class AiProbeRunnerTest {

    private final ChatModel chatModel = mock(ChatModel.class);
    private final AiProbeRunner runner = new AiProbeRunner(ChatClient.builder(chatModel), JsonMapper.builder().build());

    @BeforeEach
    void setModelOptions() {
        when(chatModel.getOptions()).thenReturn(OpenAiChatOptions.builder().model("probe-model").build());
    }

    @Test
    void mapsTheStructuredResponseFromOneModelCall() {
        respond("""
                {"status":"NO_CANDIDATES","candidates":[],"reason":"제공된 수령 장소가 없습니다."}
                """);

        var result = runner.probe();

        assertEquals(AiProbeRunner.ProbeStatus.NO_CANDIDATES, result.status());
        assertTrue(result.candidates().isEmpty());
        assertEquals("제공된 수령 장소가 없습니다.", result.reason());
        verify(chatModel).call(any(Prompt.class));
    }

    @Test
    void returnsTheJavaFallbackWhenTheModelTimesOut() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException(new HttpTimeoutException("timeout")));

        var result = runner.probe();

        assertEquals(AiProbeRunner.ProbeStatus.FALLBACK, result.status());
        assertTrue(result.candidates().isEmpty());
        assertFalse(result.reason().isBlank());
        verify(chatModel).call(any(Prompt.class));
    }

    @Test
    void rejectsPlacesThatWereNotProvidedToTheModel() {
        respond("""
                {"status":"NO_CANDIDATES","candidates":[{"placeId":204}],"reason":"장소를 찾았습니다."}
                """);

        var result = runner.probe();

        assertEquals(AiProbeRunner.ProbeStatus.FALLBACK, result.status());
        assertTrue(result.candidates().isEmpty());
    }

    private void respond(String json) {
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(json)))));
    }
}
