package com.ssafy.coldtrip.ai;

import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class QuickSetupControllerTest {
    @Test
    void mapsSpringAiResponseAndFallsBackOnFailure() {
        var model = mock(ChatModel.class);
        when(model.getOptions()).thenReturn(OpenAiChatOptions.builder().model("test").build());
        String json = """
                {"origin":"부산","destination":"오사카","stops":["아사쿠사"],"city":"OSAKA",
                 "medicine":"semaglutide","quantity":2,"cooler":"ice","opened":null,"mode":null,"time":null}
                """;
        when(model.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(json)))))
                .thenThrow(new IllegalStateException(mock(com.openai.errors.RateLimitException.class)))
                .thenThrow(new IllegalStateException());
        var beans = new DefaultListableBeanFactory();
        beans.registerSingleton("builder", ChatClient.builder(model));
        var controller = new QuickSetupController(beans.getBeanProvider(ChatClient.Builder.class));
        var input = new QuickSetupController.Input("부산 출발 오사카 도착 아사쿠사 경우 오젬픽 2개 보냉팩일반");
        var result = controller.analyze(input).data();
        assertThat(result.city()).isEqualTo("OSAKA");
        assertThat(result.stops()).containsExactly("아사쿠사");
        assertThat(result.mode()).isNull();
        var limited = controller.analyze(input);
        assertThat(limited.data()).isNull();
        assertThat(limited.fallbackReason()).isEqualTo("PROVIDER_LIMIT");
        assertThat(controller.analyze(input).fallbackReason()).isEqualTo("UNAVAILABLE");
    }

    @Test
    void filtersUnknownPlacesAndInvalidModelValues() {
        var result = QuickSetupController.sanitize("부산 출발 오사카 도착 아사쿠사 경우",
                new QuickSetupController.Conditions("부산", "오사카", List.of("아사쿠사", "시부야"),
                        "OSAKA", "guess", "semaglutide", 200, null, "ice", "25:00"));
        assertThat(result.origin()).isEqualTo("부산");
        assertThat(result.destination()).isEqualTo("오사카");
        assertThat(result.stops()).containsExactly("아사쿠사");
        assertThat(result.mode()).isNull();
        assertThat(result.time()).isNull();
        assertThat(result.quantity()).isNull();
    }
}
