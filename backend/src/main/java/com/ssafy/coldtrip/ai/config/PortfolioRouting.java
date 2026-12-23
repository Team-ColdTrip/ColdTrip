package com.ssafy.coldtrip.ai.config;

import java.util.List;
import java.util.Map;

import org.springframework.ai.model.openai.autoconfigure.OpenAiChatProperties;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Spring의 Map 바인딩이 배열과 숫자를 문자열 키 맵으로 바꾸지 않도록 타입을 보존한다. */
@Component
@Profile("ai-live & portfolio")
final class PortfolioRouting implements BeanPostProcessor {
    @Override
    public Object postProcessBeforeInitialization(Object bean, String name) {
        if (bean instanceof OpenAiChatProperties chat
                && "https://openrouter.ai/api/v1".equals(chat.getBaseUrl())) {
            chat.setExtraBody(Map.of(
                    "models", List.of(chat.getModel(), "deepseek/deepseek-v4.1-flash-1214",
                            "mistralai/mistral-nemo", "openrouter/free"),
                    "provider", Map.of("max_price", Map.of("prompt", 0.03, "completion", 0.15))));
        }
        return bean;
    }
}
