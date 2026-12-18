package com.ssafy.coldtrip.ai.service;

/** 답변에 인용할 수 있는 공개 규정 문서의 최소 메타데이터다. */
public record RegulationSource(String id, String title, String url, String verifiedOn,
                               String type, String region, String excerpt) {

    /** 문서가 특정 도시 규정인지, 여러 지역에 공통으로 참고할 수 있는지 확인한다. */
    public boolean appliesTo(String cityCode) {
        if (region == null || cityCode == null) {
            return false;
        }
        return "GLOBAL".equalsIgnoreCase(region) || region.equalsIgnoreCase(cityCode);
    }
}
