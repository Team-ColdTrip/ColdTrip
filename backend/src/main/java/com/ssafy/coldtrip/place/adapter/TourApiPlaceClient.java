package com.ssafy.coldtrip.place.adapter;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.ssafy.coldtrip.place.dto.PlacePhoto;
import com.ssafy.coldtrip.place.dto.PlaceSearchResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriUtils;
import tools.jackson.databind.JsonNode;

@Component
public class TourApiPlaceClient {
    private final RestClient http;
    private final String apiKey;

    @Autowired
    public TourApiPlaceClient(@Value("${coldtrip.tour-api.api-key}") String apiKey) {
        this(client(), apiKey);
    }

    TourApiPlaceClient(RestClient http, String apiKey) {
        this.http = http;
        this.apiKey = apiKey.strip();
    }

    private static RestClient client() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofMillis(3000));
        return RestClient.builder().baseUrl("https://apis.data.go.kr/B551011/KorService2")
                .requestFactory(factory).build();
    }

    public List<PlaceSearchResult> search(Integer regionCode, Integer contentType, String query) {
        if (apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "국내 장소 검색이 설정되지 않았어요.");
        }

        JsonNode payload;
        try {
            // The portal supplies both encoded and decoded keys. Expand a decoded value once.
            String key = UriUtils.decode(apiKey, StandardCharsets.UTF_8);
            payload = http.get().uri(uri -> {
                uri.path(query == null ? "/areaBasedList2" : "/searchKeyword2")
                        .queryParam("serviceKey", "{serviceKey}")
                        .queryParam("MobileOS", "ETC")
                        .queryParam("MobileApp", "ColdTrip")
                        .queryParam("_type", "json")
                        .queryParam("pageNo", 1)
                        .queryParam("numOfRows", 30)
                        .queryParamIfPresent("lDongRegnCd", Optional.ofNullable(regionCode))
                        .queryParamIfPresent("contentTypeId", Optional.ofNullable(contentType));
                return query == null ? uri.build(key) : uri.queryParam("keyword", "{keyword}").build(key, query);
            }).retrieve().body(JsonNode.class);
        } catch (RestClientException | IllegalArgumentException exception) {
            // The upstream request URL can contain the API key.
            throw unavailable();
        }

        if (payload == null || !"0000".equals(payload.path("response").path("header").path("resultCode").asString(""))) {
            throw unavailable();
        }
        JsonNode body = payload.path("response").path("body");
        if (body.path("totalCount").asInt(-1) == 0) {
            return List.of();
        }
        JsonNode items = body.path("items").path("item");
        if (!items.isArray()) {
            throw unavailable();
        }

        var places = new ArrayList<PlaceSearchResult>();
        for (JsonNode item : items) {
            String id = item.path("contentid").asString("");
            String title = item.path("title").asString("");
            double lat = item.path("mapy").asDouble(Double.NaN);
            double lng = item.path("mapx").asDouble(Double.NaN);
            if (!id.isBlank() && !title.isBlank() && Math.abs(lat) <= 90 && Math.abs(lng) <= 180
                    && lat != 0 && lng != 0) {
                String address = (item.path("addr1").asString("") + " " + item.path("addr2").asString("")).strip();
                int itemContentType = item.path("contenttypeid").asInt(0);
                places.add(new PlaceSearchResult(null, title, null, lat, lng, "TOUR_API", address, id,
                        photo(item), itemContentType == 0 ? null : itemContentType));
            }
        }
        return places;
    }

    private static PlacePhoto photo(JsonNode item) {
        String url = item.path("firstimage2").asString("").strip();
        if (url.isEmpty()) {
            url = item.path("firstimage").asString("").strip();
        }
        try {
            URI image = URI.create(url);
            if (image.getHost() == null || image.getUserInfo() != null) return null;
            if ("http".equalsIgnoreCase(image.getScheme())) {
                url = "https" + url.substring(url.indexOf(':'));
            } else if (!"https".equalsIgnoreCase(image.getScheme())) {
                return null;
            }
            return new PlacePhoto(url, "TOUR_API", null, null, license(item.path("cpyrhtDivCd").asString("")), null);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static String license(String copyrightType) {
        return switch (copyrightType.strip()) {
            case "Type1" -> "공공누리 제1유형(출처표시)";
            case "Type2" -> "공공누리 제2유형(출처표시·상업용 금지)";
            case "Type3" -> "공공누리 제3유형(출처표시·변경금지)";
            case "Type4" -> "공공누리 제4유형(출처표시·상업용 금지·변경금지)";
            default -> null;
        };
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "국내 장소 검색에 연결할 수 없어요.");
    }
}
