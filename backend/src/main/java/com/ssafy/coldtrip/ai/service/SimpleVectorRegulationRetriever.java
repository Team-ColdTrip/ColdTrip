package com.ssafy.coldtrip.ai.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import jakarta.annotation.PostConstruct;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** ai-live 프로필에서 공식 문서를 임베딩하고 관련 근거만 검색한다. */
@Component
@Profile("ai-live & !portfolio")
public class SimpleVectorRegulationRetriever implements RegulationRetriever {
    private static final Logger log = LoggerFactory.getLogger(SimpleVectorRegulationRetriever.class);
    private final SimpleVectorStore vectorStore;
    private final List<RegulationSource> sources;
    private volatile boolean ready;

    public SimpleVectorRegulationRetriever(SimpleVectorStore vectorStore, RegulationCatalog catalog) {
        this.vectorStore = vectorStore;
        this.sources = catalog.all();
    }

    @PostConstruct
    void index() {
        try {
            vectorStore.add(sources.stream().map(SimpleVectorRegulationRetriever::document).toList());
            ready = true;
        } catch (RuntimeException exception) {
            log.warn("Regulation embedding index is unavailable ({}).", exception.getClass().getSimpleName());
        }
    }

    @Override
    public List<RegulationSource> retrieve(String question, String cityCode) {
        if (!ready || cityCode == null || cityCode.isBlank()) {
            return List.of();
        }
        String city = cityCode.strip().toUpperCase(Locale.ROOT);
        var filters = new FilterExpressionBuilder();
        var regionFilter = filters.or(
                filters.eq("region", "GLOBAL"),
                filters.eq("region", city));
        var searchFilter = filters.and(
                filters.eq("documentType", "regulation"),
                regionFilter).build();
        var request = SearchRequest.builder().query(question).topK(3)
                .similarityThreshold(0.2).filterExpression(searchFilter).build();
        Set<String> ids = new LinkedHashSet<>();
        try {
            for (Document result : vectorStore.similaritySearch(request)) {
                ids.add(result.getId());
            }
        } catch (RuntimeException exception) {
            log.warn("Regulation vector search failed ({}).", exception.getClass().getSimpleName());
            return List.of();
        }
        return sources.stream()
                .filter(source -> source.appliesTo(city))
                .filter(source -> ids.contains(source.id()))
                .toList();
    }

    private static Document document(RegulationSource source) {
        String text = source.title() + "\n" + source.excerpt() + "\n유형: " + source.type();
        return new Document(source.id(), text, Map.of(
                "documentType", "regulation",
                "region", source.region(),
                "url", source.url(),
                "verifiedOn", source.verifiedOn()));
    }
}
