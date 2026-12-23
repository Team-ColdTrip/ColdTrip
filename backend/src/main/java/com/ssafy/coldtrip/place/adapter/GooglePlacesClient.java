package com.ssafy.coldtrip.place.adapter;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.ssafy.coldtrip.place.dto.PlaceSearchResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

/** Google Places API(New)의 텍스트·주변 검색만 필요한 필드로 조회한다. */
@Component
public class GooglePlacesClient {
    private static final String FIELD_MASK = String.join(",",
            "places.id", "places.displayName", "places.formattedAddress", "places.location",
            "places.primaryType");
    private static final Map<String, List<String>> INCLUDED_TYPES = Map.of(
            "ATTRACTION", List.of("tourist_attraction", "museum", "park"),
            "FOOD", List.of("restaurant", "cafe", "bakery"),
            "STAY", List.of("hotel", "lodging"),
            "MEDICAL", List.of("hospital", "pharmacy", "doctor"),
            "TRANSPORT", List.of("airport", "train_station", "subway_station"),
            "SHOPPING", List.of("shopping_mall", "department_store"));
    private final RestClient http;
    private final String apiKey;

    @Autowired
    public GooglePlacesClient(@Value("${coldtrip.google.places.api-key:}") String apiKey) {
        this(client(), apiKey);
    }

    GooglePlacesClient(RestClient http, String apiKey) {
        this.http = http;
        this.apiKey = apiKey;
    }

    public List<PlaceSearchResult> searchText(String query, Double latitude, Double longitude) {
        if (apiKey.isBlank()) return List.of();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("textQuery", query);
        body.put("pageSize", 10);
        body.put("languageCode", "ko");
        if (latitude != null && longitude != null) body.put("locationBias", Map.of("circle", circle(latitude, longitude, 10_000)));
        return post("/v1/places:searchText", body);
    }

    public List<PlaceSearchResult> searchNearby(double latitude, double longitude, String category) {
        if (apiKey.isBlank()) return List.of();
        List<String> types = INCLUDED_TYPES.get(category.strip().toUpperCase(Locale.ROOT));
        if (types == null) return List.of();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("includedTypes", types);
        body.put("maxResultCount", 12);
        body.put("languageCode", "ko");
        body.put("locationRestriction", Map.of("circle", circle(latitude, longitude, 10_000)));
        return post("/v1/places:searchNearby", body);
    }

    private List<PlaceSearchResult> post(String path, Map<String, Object> body) {
        try {
            JsonNode response = http.post().uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Goog-Api-Key", apiKey)
                    .header("X-Goog-FieldMask", FIELD_MASK)
                    .body(body).retrieve().body(JsonNode.class);
            if (response == null || !response.path("places").isArray()) return List.of();
            var results = new ArrayList<PlaceSearchResult>();
            for (JsonNode place : response.path("places")) {
                addPlace(results, place);
            }
            return List.copyOf(results);
        } catch (RestClientException exception) {
            return List.of();
        }
    }

    private static Map<String, Object> circle(double latitude, double longitude, int radius) {
        return Map.of("center", Map.of("latitude", latitude, "longitude", longitude), "radius", radius);
    }

    private static void addPlace(List<PlaceSearchResult> results, JsonNode place) {
        String id = place.path("id").asString("");
        String title = place.path("displayName").path("text").asString("");
        String address = place.path("formattedAddress").asString("");
        double latitude = place.path("location").path("latitude").asDouble(Double.NaN);
        double longitude = place.path("location").path("longitude").asDouble(Double.NaN);
        if (id.isBlank() || title.isBlank() || !Double.isFinite(latitude) || !Double.isFinite(longitude)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) return;
        String primaryType = place.path("primaryType").asString("");
        results.add(new PlaceSearchResult(null, title, coldTripCategory(primaryType), latitude, longitude,
                "GOOGLE_PLACES", address, id));
    }

    private static String coldTripCategory(String type) {
        if (type.contains("airport") || type.contains("station")) return "TRANSPORT";
        if (type.contains("hospital") || type.contains("pharmacy") || type.contains("doctor")) return "MEDICAL";
        if (type.contains("hotel") || type.contains("lodging")) return "STAY";
        if (type.contains("restaurant") || type.contains("cafe") || type.contains("bakery")) return "FOOD";
        if (type.contains("shopping") || type.contains("store")) return "SHOPPING";
        return "ATTRACTION";
    }

    private static RestClient client() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofMillis(2500));
        return RestClient.builder().baseUrl("https://places.googleapis.com").requestFactory(factory).build();
    }
}
