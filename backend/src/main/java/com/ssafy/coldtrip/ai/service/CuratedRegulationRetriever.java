package com.ssafy.coldtrip.ai.service;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 임베딩 모델이 없는 기본 실행에서도 검증 문서를 결정론적으로 찾는다. */
@Component
@Profile("!ai-live | portfolio")
public class CuratedRegulationRetriever implements RegulationRetriever {
    private static final Pattern STORAGE_QUESTION = Pattern.compile(
            "야외|체류|보관|냉장|냉동|온도|약|의약품|인슐린|보냉|더위|더운");
    private static final Pattern FLIGHT_QUESTION = Pattern.compile(
            "기내|반입|항공|공항|비행|액체|가방|수하물");
    private final List<RegulationSource> sources;

    public CuratedRegulationRetriever(RegulationCatalog catalog) {
        this.sources = catalog.all();
    }

    @Override
    public List<RegulationSource> retrieve(String question, String cityCode) {
        String normalized = question.toLowerCase(Locale.ROOT);
        boolean storage = STORAGE_QUESTION.matcher(normalized).find();
        boolean flight = FLIGHT_QUESTION.matcher(normalized).find();
        return sources.stream().filter(source -> {
            if (!source.appliesTo(cityCode)) {
                return false;
            }
            if ("보관".equals(source.type())) {
                return storage || flight;
            }
            return flight;
        }).limit(3).toList();
    }
}
