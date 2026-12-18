package com.ssafy.coldtrip.place.service;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import com.ssafy.coldtrip.place.adapter.GeoapifyPlaceClient;
import com.ssafy.coldtrip.place.adapter.TourApiPlaceClient;
import com.ssafy.coldtrip.place.adapter.WikipediaPlaceClient;
import com.ssafy.coldtrip.place.adapter.WikipediaPlaceClient.PlaceReference;
import com.ssafy.coldtrip.place.dto.PlaceSearchResult;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PlaceSearchService {
    private static final Pattern HAKATA_STATION_ROAD = Pattern.compile("博多駅中央街([0-9０-９]+)号線");
    private static final Pattern SEARCH_SPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern TITLE_SEPARATOR = Pattern.compile("[;,]");
    private static final Map<String, Integer> TOUR_REGION_CODES = Map.ofEntries(
            Map.entry("SEOUL", 11), Map.entry("BUSAN", 26), Map.entry("DAEGU", 27), Map.entry("INCHEON", 28),
            Map.entry("GWANGJU", 29), Map.entry("DAEJEON", 30), Map.entry("ULSAN", 31), Map.entry("SEJONG", 36),
            Map.entry("GYEONGGI", 41), Map.entry("CHUNGBUK", 43), Map.entry("CHUNGNAM", 44), Map.entry("JEONNAM", 46),
            Map.entry("GYEONGBUK", 47), Map.entry("GYEONGNAM", 48), Map.entry("JEJU", 50), Map.entry("GANGWON", 51),
            Map.entry("JEONBUK", 52));

    private final TourApiPlaceClient tourApi;
    private final GeoapifyPlaceClient geoapify;
    private final WikipediaPlaceClient wikipedia;

    public PlaceSearchService(TourApiPlaceClient tourApi, GeoapifyPlaceClient geoapify, WikipediaPlaceClient wikipedia) {
        this.tourApi = tourApi;
        this.geoapify = geoapify;
        this.wikipedia = wikipedia;
    }

    public List<PlaceSearchResult> local(String city, Integer contentType, String query) {
        String cityCode = city == null ? null : city.strip().toUpperCase(Locale.ROOT);
        if (cityCode != null && !cityCode.matches("[A-Z][A-Z0-9_]{1,15}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색 지역을 확인해 주세요.");
        }
        if (contentType != null && (contentType < 1 || contentType > 65535)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "관광 유형을 확인해 주세요.");
        }
        String searchTerm = query == null ? null : validateQuery(query, 1);
        Integer regionCode = cityCode == null ? null : TOUR_REGION_CODES.get(cityCode);
        if (cityCode != null && regionCode == null) {
            return List.of();
        }
        return tourApi.search(regionCode, contentType, searchTerm);
    }

    public List<PlaceSearchResult> worldwide(String query) {
        String searchTerm = validateQuery(query, 2);
        List<PlaceSearchResult> places = geoapify.search(searchTerm);
        if (searchTerm.codePoints().anyMatch(character -> Character.UnicodeScript.of(character)
                == Character.UnicodeScript.HANGUL)) {
            places = prioritizeKoreanSearch(places, searchTerm);
        }
        return places.stream().map(PlaceSearchService::localizeFukuokaAddress).toList();
    }

    private List<PlaceSearchResult> prioritizeKoreanSearch(List<PlaceSearchResult> original, String searchTerm) {
        Predicate<PlaceSearchResult> matchesKorean = titleMatch(searchTerm);
        if (original.stream().anyMatch(matchesKorean)) {
            return original.stream().sorted(Comparator.comparing(matchesKorean.negate()::test)).toList();
        }
        return wikipedia.findPlace(searchTerm)
                .map(reference -> searchNearReference(reference, matchesKorean))
                .filter(places -> !places.isEmpty())
                .orElse(original);
    }

    private List<PlaceSearchResult> searchNearReference(PlaceReference reference,
            Predicate<PlaceSearchResult> matchesKorean) {
        Predicate<PlaceSearchResult> matchesName = matchesKorean.or(titleMatch(reference.koreanTitle()))
                .or(titleMatch(reference.title()));
        List<PlaceSearchResult> candidates = nearbyCandidates(reference, matchesName);
        return candidates.stream()
                .sorted(Comparator.comparing(matchesName.negate()::test)
                        .thenComparingDouble(place -> distanceFromReference(place, reference)))
                .map(place -> localizeReferenceTitle(place, reference))
                .toList();
    }

    private List<PlaceSearchResult> nearbyCandidates(PlaceReference reference, Predicate<PlaceSearchResult> matchesName) {
        List<PlaceSearchResult> autocomplete;
        try {
            autocomplete = geoapify.searchNear(reference.title(), reference.latitude(), reference.longitude());
        } catch (ResponseStatusException exception) {
            return List.of();
        }
        if (autocomplete.stream().anyMatch(matchesName)) {
            return autocomplete;
        }
        try {
            List<PlaceSearchResult> geocoded = geoapify.geocodeNear(reference.title(), reference.latitude(),
                    reference.longitude());
            return autocomplete.isEmpty() || geocoded.stream().anyMatch(matchesName) ? geocoded : autocomplete;
        } catch (ResponseStatusException exception) {
            return autocomplete;
        }
    }

    private static double distanceFromReference(PlaceSearchResult place, PlaceReference reference) {
        double latitude = place.lat() - reference.latitude();
        double longitude = (place.lng() - reference.longitude()) * Math.cos(Math.toRadians(reference.latitude()));
        return latitude * latitude + longitude * longitude;
    }

    private static Predicate<PlaceSearchResult> titleMatch(String query) {
        String normalizedQuery = compactName(query);
        return place -> TITLE_SEPARATOR.splitAsStream(place.title())
                .map(PlaceSearchService::compactName).anyMatch(normalizedQuery::equals);
    }

    private static String compactName(String value) {
        return SEARCH_SPACES.matcher(Normalizer.normalize(value, Normalizer.Form.NFKC))
                .replaceAll("").toLowerCase(Locale.ROOT);
    }

    private static PlaceSearchResult localizeReferenceTitle(PlaceSearchResult place, PlaceReference reference) {
        String originalTitle = place.title();
        if (!compactName(reference.title()).equals(compactName(originalTitle))) {
            return place;
        }
        String title = reference.koreanTitle();
        String address = place.address();
        if (address != null && (address.equals(originalTitle) || address.startsWith(originalTitle + ","))) {
            address = title + address.substring(originalTitle.length());
        }
        return withDisplayText(place, title, address);
    }

    private static PlaceSearchResult localizeFukuokaAddress(PlaceSearchResult place) {
        if (place.address() == null) {
            return place;
        }
        String address = HAKATA_STATION_ROAD.matcher(place.address()).replaceAll(match ->
                "하카타역 주오가이 " + Normalizer.normalize(match.group(1), Normalizer.Form.NFKC) + "호선");
        address = address.replace("半道橋ランプ入口", "한미치바시 램프 입구")
                .replace("Fukuoka Prefecture", "후쿠오카현");
        return address.equals(place.address()) ? place : withDisplayText(place, place.title(), address);
    }

    private static PlaceSearchResult withDisplayText(PlaceSearchResult place, String title, String address) {
        return new PlaceSearchResult(place.placeId(), title, place.category(), place.lat(), place.lng(), place.source(),
                address, place.externalId());
    }

    private static String validateQuery(String query, int minLength) {
        String value = query.strip();
        int length = value.codePointCount(0, value.length());
        if (length < minLength || length > 120 || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어 길이와 형식을 확인해 주세요.");
        }
        return value;
    }
}
