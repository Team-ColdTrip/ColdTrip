package com.ssafy.coldtrip.ai.service;

import java.util.List;

/** 모델이 제안한 진단 초안. 서비스가 숫자·출처·길이 규칙을 다시 검사한다. */
public record ReportNarration(String diagnosis, List<String> sourceIds, String guide) {
    public ReportNarration(String diagnosis, List<String> sourceIds) {
        this(diagnosis, sourceIds, null);
    }
}
