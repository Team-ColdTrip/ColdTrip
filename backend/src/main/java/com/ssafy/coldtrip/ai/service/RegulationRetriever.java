package com.ssafy.coldtrip.ai.service;

import java.util.List;

public interface RegulationRetriever {

    /** 질문과 도시에 관련된 검증 문서만 찾는다. 근거가 없으면 빈 목록이다. */
    List<RegulationSource> retrieve(String question, String cityCode);
}
