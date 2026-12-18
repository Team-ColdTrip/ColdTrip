package com.ssafy.coldtrip.news.client;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

/** 사용자 입력 URL을 받지 않고 실제 응답을 확인한 공개 피드만 등록한다. */
@Component
public class NewsFeedSourceCatalog {
    private final List<NewsFeedSource> sources = List.of(new NewsFeedSource(
            "uk-fcdo-travel",
            "GOV.UK Foreign Travel Advice",
            "https://www.gov.uk/foreign-travel-advice.atom",
            "www.gov.uk",
            null,
            Map.of("France", "PARIS", "Japan", "TOKYO", "Thailand", "BANGKOK"),
            "6h",
            "UTC"));

    public List<NewsFeedSource> all() {
        return sources;
    }
}
