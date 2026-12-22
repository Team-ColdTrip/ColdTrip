package com.ssafy.coldtrip.news.client;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;

import com.ssafy.coldtrip.news.dto.NewsDto;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.databind.JsonNode;

/** 저장을 허용한 GOV.UK 기사의 공개 설명·변경 내용·본문만 읽는다. */
@Component
public class GovUkNewsContentClient {
    private final RestClient http;

    public GovUkNewsContentClient() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(8));
        this.http = RestClient.builder().baseUrl("https://www.gov.uk").requestFactory(factory).build();
    }

    GovUkNewsContentClient(RestClient http) {
        this.http = http;
    }

    public String read(NewsDto.Item item) {
        URI uri = URI.create(item.url());
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !"www.gov.uk".equalsIgnoreCase(uri.getHost())
                || !uri.getPath().startsWith("/foreign-travel-advice/")) {
            throw new IllegalArgumentException("허용되지 않은 뉴스 원문입니다.");
        }
        JsonNode root = http.get().uri("/api/content" + uri.getPath()).retrieve().body(JsonNode.class);
        if (root == null) throw new IllegalStateException("뉴스 본문이 비어 있습니다.");
        var text = new StringBuilder();
        append(text, root.path("description").asString(""));
        append(text, root.path("details").path("change_description").asString(""));
        JsonNode parts = root.path("details").path("parts");
        if (parts.isArray()) {
            for (int index = 0; index < Math.min(2, parts.size()); index++) {
                append(text, parts.get(index).path("title").asString(""));
                append(text, parts.get(index).path("body").asString(""));
            }
        }
        String cleaned = HtmlUtils.htmlUnescape(text.toString()
                .replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ")
                .replaceAll("<[^>]+>", " "))
                .replaceAll("\\s+", " ").replaceAll("\\s+([.,!?])", "$1").strip();
        if (cleaned.isBlank()) throw new IllegalStateException("뉴스 본문이 비어 있습니다.");
        return cleaned.codePointCount(0, cleaned.length()) <= 12_000 ? cleaned
                : cleaned.substring(0, cleaned.offsetByCodePoints(0, 12_000));
    }

    private static void append(StringBuilder text, String value) {
        if (value != null && !value.isBlank()) text.append(' ').append(value);
    }
}
