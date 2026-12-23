package com.ssafy.coldtrip.ai.service;

import java.io.IOException;
import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/** 검증된 공개 문서 목록을 한 곳에서 읽어 키워드 검색과 벡터 색인이 함께 쓴다. */
@Component
public class RegulationCatalog {
    private static final TypeReference<List<RegulationSource>> SOURCE_LIST = new TypeReference<>() { };

    private final List<RegulationSource> sources;

    public RegulationCatalog(ObjectMapper json) {
        try (var input = new ClassPathResource("ai/regulations.json").getInputStream()) {
            sources = List.copyOf(json.readValue(input, SOURCE_LIST));
        } catch (IOException exception) {
            throw new IllegalStateException("규정 문서 목록을 읽을 수 없습니다.", exception);
        }
    }

    public List<RegulationSource> all() {
        return sources;
    }
}
