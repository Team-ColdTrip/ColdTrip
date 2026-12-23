package com.ssafy.coldtrip.news.client;

import java.util.Map;

/** 코드에 고정된 허용 피드만 수집하도록 출처·갱신 주기·시간대를 함께 보관한다. */
public record NewsFeedSource(String id, String name, String url, String allowedHost,
                             String defaultCityCode, Map<String, String> titleCityCodes,
                             String refreshInterval, String timezone) {

    public NewsFeedSource {
        titleCityCodes = Map.copyOf(titleCityCodes);
    }
}
