package com.ssafy.coldtrip.ai.service;

import java.util.Map;

/** W11 벡터 저장소에 뉴스·규정 문서를 안정 ID로 추가하는 공통 계약이다. */
public interface VectorDocumentIndexer {

    void index(String id, String text, Map<String, Object> metadata);
}
