package com.ssafy.coldtrip.place.adapter;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.MissingNode;

@Component
public class WikipediaPlaceClient {
    private static final String PLACE_QUERY = "/w/api.php?action=query&format=json&formatversion=2"
            + "&prop=langlinks|coordinates&lllang=en&colimit=1&coprimary=primary&redirects=1&titles={title}";
    private static final String COORDINATE_QUERY = "https://en.wikipedia.org/w/api.php?action=query&format=json"
            + "&formatversion=2&prop=coordinates&colimit=1&coprimary=primary&redirects=1&titles={title}";
    private static final String TITLE_QUERY = "/w/api.php?action=query&format=json&formatversion=2"
            + "&prop=langlinks&lllang=en&colimit=1&redirects=1&titles={title}";

    private final RestClient http;

    @Autowired
    public WikipediaPlaceClient() {
        this(client());
    }

    WikipediaPlaceClient(RestClient http) {
        this.http = http;
    }

    private static RestClient client() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofMillis(1500));
        return RestClient.builder().baseUrl("https://ko.wikipedia.org").requestFactory(factory)
                .defaultHeader(HttpHeaders.USER_AGENT, "ColdTrip/0.1 (https://github.com/Team-ColdTrip/ColdTrip)")
                .build();
    }

    public Optional<PlaceReference> findPlace(String title) {
        if (title.contains("|")) {
            return Optional.empty();
        }
        try {
            JsonNode page = page(PLACE_QUERY, title);
            String englishTitle = page.path("langlinks").path(0).path("title").asString("");
            if (englishTitle.isBlank()) {
                return Optional.empty();
            }
            String koreanTitle = page.path("title").asString(title);
            return reference(englishTitle, koreanTitle, page)
                    .or(() -> reference(englishTitle, koreanTitle, page(COORDINATE_QUERY, englishTitle)));
        } catch (RestClientException exception) {
            return Optional.empty();
        }
    }

    /** 좌표 없이 한국어 문서 제목과 영어 문서 제목만 확인한다. 검색 결과 제목을 한국어로 되돌릴 때 쓴다. */
    public Optional<TitlePair> findTitles(String title) {
        if (title.contains("|")) {
            return Optional.empty();
        }
        try {
            JsonNode page = page(TITLE_QUERY, title);
            String englishTitle = page.path("langlinks").path(0).path("title").asString("");
            if (englishTitle.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new TitlePair(englishTitle, page.path("title").asString(title)));
        } catch (RestClientException exception) {
            return Optional.empty();
        }
    }

    private JsonNode page(String path, String title) {
        JsonNode body = http.get().uri(path, title).retrieve().body(JsonNode.class);
        return body == null ? MissingNode.getInstance()
                : body.path("query").path("pages").path(0);
    }

    private static Optional<PlaceReference> reference(String title, String koreanTitle, JsonNode page) {
        JsonNode coordinate = page.path("coordinates").path(0);
        double latitude = coordinate.path("lat").asDouble(Double.NaN);
        double longitude = coordinate.path("lon").asDouble(Double.NaN);
        if ("earth".equals(coordinate.path("globe").asString(""))
                && Math.abs(latitude) <= 90 && Math.abs(longitude) <= 180) {
            return Optional.of(new PlaceReference(title, koreanTitle, latitude, longitude));
        }
        return Optional.empty();
    }

    public record PlaceReference(String title, String koreanTitle, double latitude, double longitude) {
    }

    public record TitlePair(String title, String koreanTitle) {
    }
}
