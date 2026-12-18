package com.ssafy.coldtrip.ai.service;

/** 답변에 인용할 수 있는 공개 규정 문서의 최소 메타데이터다. */
public record RegulationSource(String id, String title, String url, String verifiedOn,
                               String type, String excerpt) {
}
