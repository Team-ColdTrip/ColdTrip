package com.ssafy.coldtrip.ai.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
public class SpringAiConfig {

    /** ai-live에서만 임베딩 모델을 사용하는 메모리 벡터 저장소를 만든다. */
    @Bean
    @Profile("ai-live & !portfolio")
    public SimpleVectorStore regulationVectorStore(EmbeddingModel embeddingModel) {
        return SimpleVectorStore.builder(embeddingModel).build();
    }
}
