package com.ssafy.coldtrip.news.service;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/** fragment와 알려진 추적 파라미터만 지우고 기사 식별 쿼리는 유지한다. */
@Component
public class NewsUrlNormalizer {
    private static final Set<String> TRACKING = Set.of(
            "fbclid", "gclid", "mc_cid", "mc_eid", "ref", "source");

    public String normalize(String value) {
        URI uri = URI.create(value.strip());
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
            throw new IllegalArgumentException("허용된 HTTPS 뉴스 URL이 아닙니다.");
        }
        var query = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
        Map<String, List<String>> kept = new TreeMap<>();
        query.forEach((key, values) -> {
            if (!tracking(key)) {
                kept.put(key, new ArrayList<>(values));
            }
        });

        var clean = UriComponentsBuilder.fromUri(uri).replaceQuery(null).fragment(null);
        kept.forEach((key, values) -> values.forEach(item -> clean.queryParam(key, item)));
        return clean.build().encode().toUriString();
    }

    private static boolean tracking(String key) {
        String lower = key.toLowerCase(java.util.Locale.ROOT);
        return lower.startsWith("utm_") || TRACKING.contains(lower);
    }
}
