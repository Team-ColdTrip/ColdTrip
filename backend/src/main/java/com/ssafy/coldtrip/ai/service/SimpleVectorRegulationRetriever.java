package com.ssafy.coldtrip.ai.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.annotation.PostConstruct;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** ai-live 프로필에서 공식 문서를 임베딩하고 관련 근거만 검색한다. */
@Component
@Profile("ai-live")
public class SimpleVectorRegulationRetriever implements RegulationRetriever {
    private final SimpleVectorStore vectorStore;
    private final List<RegulationSource> sources;

    public SimpleVectorRegulationRetriever(SimpleVectorStore vectorStore, RegulationCatalog catalog) {
        this.vectorStore = vectorStore;
        this.sources = catalog.all();
    }

    @PostConstruct
    void index() {
        vectorStore.add(sources.stream().map(SimpleVectorRegulationRetriever::document).toList());
    }

    @Override
    public List<RegulationSource> retrieve(String question, String cityCode) {
        var request = SearchRequest.builder().query(question).topK(3).similarityThreshold(0.2).build();
        Set<String> ids = new LinkedHashSet<>();
        for (Document result : vectorStore.similaritySearch(request)) {
            ids.add(result.getId());
        }
        return sources.stream().filter(source -> ids.contains(source.id())).toList();
    }

    private static Document document(RegulationSource source) {
        String text = source.title() + "\n" + source.excerpt() + "\n유형: " + source.type();
        return new Document(source.id(), text, Map.of("url", source.url(), "verifiedOn", source.verifiedOn()));
    }
}
