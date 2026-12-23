package com.ssafy.coldtrip.place.adapter;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

import com.ssafy.coldtrip.place.dto.PlaceSearchResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

@Component
public class GeoapifyPlaceClient {
    private final RestClient http;
    private final String apiKey;

    @Autowired
    public GeoapifyPlaceClient(@Value("${coldtrip.geoapify.api-key}") String apiKey) {
        this(client(), apiKey);
    }

    GeoapifyPlaceClient(RestClient http, String apiKey) {
        this.http = http;
        this.apiKey = apiKey;
    }

    private static RestClient client() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofMillis(2500));
        return RestClient.builder().baseUrl("https://api.geoapify.com").requestFactory(factory).build();
    }

    public List<PlaceSearchResult> search(String query) {
        return search("/v1/geocode/autocomplete", query, Optional.empty(), false);
    }

    public List<PlaceSearchResult> searchDomestic(String query) {
        return search("/v1/geocode/search", query, Optional.of("countrycode:kr"), true);
    }

    public List<PlaceSearchResult> searchNear(String query, double latitude, double longitude) {
        return search("/v1/geocode/autocomplete", query, nearbyFilter(latitude, longitude), false);
    }

    public List<PlaceSearchResult> geocodeNear(String query, double latitude, double longitude) {
        return search("/v1/geocode/search", query, nearbyFilter(latitude, longitude), false);
    }

    private static Optional<String> nearbyFilter(double latitude, double longitude) {
        return Optional.of("circle:" + longitude + "," + latitude + ",3000");
    }

    public List<PlaceSearchResult> findRailwaysNear(double latitude, double longitude) {
        String location = longitude + "," + latitude;
        JsonNode response;
        try {
            response = http.get().uri("/v2/places?categories=public_transport.train&filter={filter}"
                            + "&bias={bias}&limit=6&lang=ko&apiKey={key}",
                            "circle:" + location + ",600", "proximity:" + location, apiKey)
                    .retrieve().body(JsonNode.class);
        } catch (RestClientException exception) {
            throw unavailable();
        }
        if (response == null || !response.path("features").isArray()) throw unavailable();

        var results = new ArrayList<PlaceSearchResult>();
        for (JsonNode feature : response.path("features")) {
            addPlace(results, feature.path("properties"), true);
        }
        return results;
    }

    public List<PlaceSearchResult> findNearby(double latitude, double longitude, String category) {
        if (apiKey.isBlank()) throw unavailable();
        String geoapifyCategory = switch (category.strip().toUpperCase(Locale.ROOT)) {
            case "ATTRACTION" -> "tourism,leisure.park";
            case "FOOD" -> "catering.restaurant,catering.cafe,catering.fast_food";
            case "STAY" -> "accommodation.hotel,accommodation.guest_house";
            case "MEDICAL" -> "healthcare.hospital,healthcare.pharmacy";
            case "TRANSPORT" -> "public_transport.train,public_transport.subway";
            case "SHOPPING" -> "commercial.shopping_mall,commercial.department_store";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "장소 유형을 확인해 주세요.");
        };
        String location = longitude + "," + latitude;
        try {
            JsonNode response = http.get().uri(uri -> uri.path("/v2/places")
                            .queryParam("categories", geoapifyCategory)
                            .queryParam("filter", "circle:" + location + ",10000")
                            .queryParam("bias", "proximity:" + location)
                            .queryParam("limit", 12)
                            .queryParam("lang", "ko")
                            .queryParam("apiKey", apiKey).build())
                    .retrieve().body(JsonNode.class);
            if (response == null || !response.path("features").isArray()) throw unavailable();
            var results = new ArrayList<PlaceSearchResult>();
            for (JsonNode feature : response.path("features")) {
                int before = results.size();
                addPlaceAnyRegion(results, feature.path("properties"));
                if (results.size() > before) {
                    PlaceSearchResult place = results.removeLast();
                    results.add(new PlaceSearchResult(null, place.title(), category.strip().toUpperCase(Locale.ROOT),
                            place.lat(), place.lng(), place.source(), place.address(), place.externalId()));
                }
            }
            return List.copyOf(results);
        } catch (RestClientException exception) {
            throw unavailable();
        }
    }
    private List<PlaceSearchResult> search(String operation, String query, Optional<String> filter, boolean domestic) {
        if (apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "해외 장소 검색이 설정되지 않았어요.");
        }
        JsonNode response;
        try {
            response = http.get().uri(uri -> uri.path(operation)
                    .queryParam("text", "{query}")
                    .queryParam("format", "json")
                    .queryParam("limit", 6)
                    .queryParam("lang", "ko")
                    .queryParam("apiKey", "{key}")
                    .queryParamIfPresent("filter", filter)
                    .build(query, apiKey)).retrieve().body(JsonNode.class);
        } catch (RestClientException exception) {
            // The upstream request URL can contain the API key.
            throw unavailable();
        }
        if (response == null || !response.path("results").isArray()) throw unavailable();

        var results = new ArrayList<PlaceSearchResult>();
        for (JsonNode result : response.path("results")) {
            addPlace(results, result, domestic);
        }
        return results;
    }

    private static void addPlace(List<PlaceSearchResult> results, JsonNode result, boolean domestic) {
        boolean inKorea = "kr".equalsIgnoreCase(result.path("country_code").asString(""));
        if (inKorea != domestic) return;
        addPlaceAnyRegion(results, result);
    }

    private static void addPlaceAnyRegion(List<PlaceSearchResult> results, JsonNode result) {
        String address = result.path("formatted").asString("");
        String name = result.path("name").asString("");
        String id = result.path("place_id").asString("");
        double lat = result.path("lat").asDouble(Double.NaN);
        double lng = result.path("lon").asDouble(Double.NaN);
        if (!id.isBlank() && !address.isBlank() && Double.isFinite(lat) && Double.isFinite(lng)
                && Math.abs(lat) <= 90 && Math.abs(lng) <= 180) {
            results.add(new PlaceSearchResult(null, name.isBlank() ? address : name,
                    null, lat, lng, "GEOAPIFY", address, id));
        }
    }

    public Map<String, PlaceDetails> placeDetails(Set<String> ids) {
        if (apiKey.isBlank()) return Map.of();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Map<String, CompletableFuture<Optional<PlaceDetails>>> requests = new HashMap<>();
            ids.forEach(id -> requests.put(id, CompletableFuture.supplyAsync(() -> placeDetails(id), executor)));
            Map<String, PlaceDetails> details = new HashMap<>();
            requests.forEach((id, request) -> request.join().ifPresent(place -> details.put(id, place)));
            return details;
        }
    }

    private Optional<PlaceDetails> placeDetails(String id) {
        try {
            JsonNode response = http.get().uri("/v2/place-details?id={id}&features=details&apiKey={key}", id, apiKey)
                    .retrieve().body(JsonNode.class);
            if (response == null) return Optional.empty();
            JsonNode properties = response.path("features").path(0).path("properties");
            JsonNode datasource = properties.path("datasource");
            if (!"details".equals(properties.path("feature_type").asString(""))
                    || !"openstreetmap".equalsIgnoreCase(datasource.path("sourcename").asString(""))) {
                return Optional.empty();
            }
            JsonNode tags = datasource.path("raw");
            String name = properties.path("name").asString("");
            return Optional.of(new PlaceDetails(tags.path("wikipedia").asString(""),
                    name.isBlank() ? tags.path("name").asString("") : name));
        } catch (RestClientException exception) {
            return Optional.empty();
        }
    }

    public record PlaceDetails(String wikipedia, String name) {
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "해외 장소 검색에 연결할 수 없어요.");
    }
}
