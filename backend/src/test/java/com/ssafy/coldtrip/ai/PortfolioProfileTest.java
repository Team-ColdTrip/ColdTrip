package com.ssafy.coldtrip.ai;

import com.ssafy.coldtrip.ai.service.CuratedRegulationRetriever;
import com.ssafy.coldtrip.community.service.ReviewSummaryBatch;
import com.ssafy.coldtrip.news.service.SpringAiNewsSummarizer;
import com.ssafy.coldtrip.news.service.StoredNewsIndexStartup;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles({"ai-live", "portfolio"})
@SpringBootTest(properties = {"OPENROUTER_API_KEY=test-only",
        "coldtrip.security.jwt.secret=portfolio-test-placeholder-secret-32-bytes"})
class PortfolioProfileTest {
    @MockitoBean
    StoredNewsIndexStartup startup;

    @Test
    void usesLocalRetrievalAndKeepsMonthlyNewsChat(@Autowired ApplicationContext context) {
        assertThat(context.getBeansOfType(EmbeddingModel.class)).isEmpty();
        assertThat(context.getBeansOfType(ReviewSummaryBatch.class)).isEmpty();
        assertThat(context.getBeansOfType(CuratedRegulationRetriever.class)).hasSize(1);
        assertThat(context.getBeansOfType(SpringAiNewsSummarizer.class)).hasSize(1);
        var options = (org.springframework.ai.openai.OpenAiChatOptions)
                context.getBean(org.springframework.ai.chat.model.ChatModel.class).getDefaultOptions();
        assertThat(options.getModel()).isEqualTo("nvidia/nemotron-3.5-super-vl:free");
        assertThat(options.getExtraBody().get("models")).isEqualTo(java.util.List.of(
                "nvidia/nemotron-3.5-super-vl:free", "qwen/qwen4-35b-a3b", "deepseek/deepseek-v4.1-flash-1214"));
        assertThat(options.getExtraBody().get("provider")).isEqualTo(
                java.util.Map.of("max_price", java.util.Map.of("prompt", 0.03, "completion", 0.15)));
    }
}
