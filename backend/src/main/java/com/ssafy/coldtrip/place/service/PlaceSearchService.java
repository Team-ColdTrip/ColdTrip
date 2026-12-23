package com.ssafy.coldtrip.place.service;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.ssafy.coldtrip.place.adapter.GeoapifyPlaceClient;
import com.ssafy.coldtrip.place.adapter.GooglePlacesClient;
import com.ssafy.coldtrip.place.adapter.PlacePhotoClient;
import com.ssafy.coldtrip.place.adapter.TourApiPlaceClient;
import com.ssafy.coldtrip.place.adapter.WikipediaPlaceClient;
import com.ssafy.coldtrip.place.adapter.WikipediaPlaceClient.PlaceReference;
import com.ssafy.coldtrip.place.adapter.WikipediaPlaceClient.TitlePair;
import com.ssafy.coldtrip.place.dto.PlacePhoto;
import com.ssafy.coldtrip.place.dto.PlaceSearchResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;

@Service
public class PlaceSearchService {
    private static final Pattern HAKATA_STATION_ROAD = Pattern.compile("博多駅中央街([0-9０-９]+)号線");
    private static final Pattern SEARCH_SPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern TITLE_SEPARATOR = Pattern.compile("[;,]");
    private static final Pattern GEOAPIFY_ID = Pattern.compile("[0-9a-fA-F]{2,512}");
    private static final Map<String, DomesticRegion> DOMESTIC_REGIONS = Map.ofEntries(
            Map.entry("SEOUL", new DomesticRegion(11, "서울")), Map.entry("BUSAN", new DomesticRegion(26, "부산")),
            Map.entry("DAEGU", new DomesticRegion(27, "대구")), Map.entry("INCHEON", new DomesticRegion(28, "인천")),
            Map.entry("GWANGJU", new DomesticRegion(29, "광주")), Map.entry("DAEJEON", new DomesticRegion(30, "대전")),
            Map.entry("ULSAN", new DomesticRegion(31, "울산")), Map.entry("SEJONG", new DomesticRegion(36, "세종")),
            Map.entry("GYEONGGI", new DomesticRegion(41, "경기")), Map.entry("CHUNGBUK", new DomesticRegion(43, "충청북도")),
            Map.entry("CHUNGNAM", new DomesticRegion(44, "충청남도")), Map.entry("JEONNAM", new DomesticRegion(46, "전라남도")),
            Map.entry("GYEONGBUK", new DomesticRegion(47, "경상북도")), Map.entry("GYEONGNAM", new DomesticRegion(48, "경상남도")),
            Map.entry("JEJU", new DomesticRegion(50, "제주")), Map.entry("GANGWON", new DomesticRegion(51, "강원")),
            Map.entry("JEONBUK", new DomesticRegion(52, "전북|전라북도")));

    private static final TypeReference<List<PlaceSearchResult>> RESULT_LIST = new TypeReference<>() { };
    private static final TypeReference<Map<String, PlacePhoto>> PHOTO_MAP = new TypeReference<>() { };

    private final TourApiPlaceClient tourApi;
    private final GeoapifyPlaceClient geoapify;
    private final GooglePlacesClient google;
    private final WikipediaPlaceClient wikipedia;
    private final PlacePhotoClient photos;
    private final PlaceSearchCache cache;

    public PlaceSearchService(TourApiPlaceClient tourApi, GeoapifyPlaceClient geoapify, WikipediaPlaceClient wikipedia,
            PlacePhotoClient photos, GooglePlacesClient google) {
        this(tourApi, geoapify, wikipedia, photos, google, null);
    }

    @Autowired
    public PlaceSearchService(TourApiPlaceClient tourApi, GeoapifyPlaceClient geoapify, WikipediaPlaceClient wikipedia,
            PlacePhotoClient photos, GooglePlacesClient google, PlaceSearchCache cache) {
        this.tourApi = tourApi;
        this.geoapify = geoapify;
        this.google = google;
        this.wikipedia = wikipedia;
        this.photos = photos;
        this.cache = cache;
    }

    public Map<String, PlacePhoto> photos(List<String> ids) {
        if (ids.isEmpty() || ids.size() > 6 || ids.stream().anyMatch(id -> !GEOAPIFY_ID.matcher(id).matches())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "사진을 찾을 장소를 확인해 주세요.");
        }
        String key = "coldtrip:place:photos:" + String.join(",", ids);
        Optional<Map<String, PlacePhoto>> cached = readCache(key, PHOTO_MAP);
        if (cached.isPresent()) {
            return cached.get();
        }
        Map<String, PlacePhoto> found = photos.find(geoapify.placeDetails(new LinkedHashSet<>(ids)));
        writeCache(key, found);
        return found;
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
        DomesticRegion region = cityCode == null ? null : DOMESTIC_REGIONS.get(cityCode);
        if (cityCode != null && region == null) {
            return List.of();
        }
        String key = searchCacheKey("local", cityCode, contentType, searchTerm, null, null);
        Optional<List<PlaceSearchResult>> cached = readCache(key, RESULT_LIST);
        if (cached.isPresent()) {
            return cached.get();
        }
        List<PlaceSearchResult> results = localSearch(region, contentType, searchTerm);
        writeCache(key, results);
        return results;
    }

    private List<PlaceSearchResult> localSearch(DomesticRegion region, Integer contentType, String searchTerm) {
        List<PlaceSearchResult> tourPlaces = tourApi.search(region == null ? null : region.code(), contentType, searchTerm);
        if (searchTerm == null || contentType != null || tourPlaces.stream().anyMatch(titleMatch(searchTerm))) {
            return tourPlaces;
        }

        Predicate<PlaceSearchResult> inRegion = place -> region == null || region.contains(place.address());
        List<PlaceSearchResult> supplemental = findDomesticMatches(searchTerm, inRegion);
        return Stream.concat(supplemental.stream(), tourPlaces.stream()).limit(30).toList();
    }

    private List<PlaceSearchResult> findDomesticMatches(String searchTerm, Predicate<PlaceSearchResult> inRegion) {
        List<PlaceSearchResult> candidates;
        try {
            candidates = geoapify.searchDomestic(searchTerm).stream().filter(inRegion).toList();
        } catch (ResponseStatusException exception) {
            return List.of();
        }

        Predicate<PlaceSearchResult> matchesName = titleMatch(searchTerm);
        List<PlaceSearchResult> stations = findVerifiedRailways(searchTerm, candidates, inRegion, matchesName);
        return stations.isEmpty() ? candidates.stream().filter(matchesName).toList() : stations;
    }

    private List<PlaceSearchResult> findVerifiedRailways(String searchTerm, List<PlaceSearchResult> candidates,
            Predicate<PlaceSearchResult> inRegion, Predicate<PlaceSearchResult> matchesName) {
        if (searchTerm.length() < 2 || !searchTerm.endsWith("역")) {
            return List.of();
        }

        Predicate<PlaceSearchResult> matchesRailway = matchesName.or(titleMatch(searchTerm.substring(0,
                searchTerm.length() - 1)));
        return candidates.stream().filter(matchesRailway).findFirst()
                .map(origin -> searchRailwaysNear(origin, inRegion.and(matchesRailway), searchTerm))
                .orElseGet(List::of);
    }

    private List<PlaceSearchResult> searchRailwaysNear(PlaceSearchResult origin,
            Predicate<PlaceSearchResult> matchesRailway, String searchTerm) {
        try {
            return geoapify.findRailwaysNear(origin.lat(), origin.lng()).stream()
                    .filter(matchesRailway).map(place -> renamePlace(place, searchTerm)).toList();
        } catch (ResponseStatusException exception) {
            return List.of();
        }
    }

    public List<PlaceSearchResult> worldwide(String query) {
        return worldwide(query, null, null);
    }

    public List<PlaceSearchResult> worldwide(String query, Double latitude, Double longitude) {
        String searchTerm = validateQuery(query, 2);
        validateCoordinates(latitude, longitude);
        String key = searchCacheKey("worldwide", null, null, searchTerm, latitude, longitude);
        Optional<List<PlaceSearchResult>> cached = readCache(key, RESULT_LIST);
        if (cached.isPresent()) {
            return cached.get();
        }
        List<PlaceSearchResult> results = worldwideSearch(searchTerm, latitude, longitude);
        writeCache(key, results);
        return results;
    }

    private List<PlaceSearchResult> worldwideSearch(String searchTerm, Double latitude, Double longitude) {
        List<PlaceSearchResult> googlePlaces = google.searchText(searchTerm, latitude, longitude);
        if (googlePlaces != null && !googlePlaces.isEmpty()) {
            return localizeKoreanTitles(googlePlaces, searchTerm);
        }
        List<PlaceSearchResult> places = geoapify.search(searchTerm);
        if (containsHangul(searchTerm)) {
            places = prioritizeKoreanSearch(places, searchTerm);
        }
        return places.stream().map(PlaceSearchService::localizeFukuokaAddress).toList();
    }

    /** Google Places가 영문 제목만 돌려준 한글 검색어는 위키백과 문서 제목으로 한국어 이름을 되찾는다. */
    private List<PlaceSearchResult> localizeKoreanTitles(List<PlaceSearchResult> places, String searchTerm) {
        if (!containsHangul(searchTerm) || places.stream().anyMatch(place -> containsHangul(place.title()))) {
            return places;
        }
        for (String candidate : koreanTitleCandidates(searchTerm)) {
            Optional<TitlePair> pair = wikipedia.findTitles(candidate);
            if (pair.isEmpty()) {
                continue;
            }
            List<PlaceSearchResult> localized = places.stream()
                    .map(place -> localizeTitle(place, pair.get().title(), pair.get().koreanTitle())).toList();
            if (localized.stream().anyMatch(place -> containsHangul(place.title()))) {
                return localized;
            }
        }
        return places;
    }

    private static List<String> koreanTitleCandidates(String searchTerm) {
        LinkedHashSet<String> candidates = new LinkedHashSet<>();
        // '오사카 난바'처럼 도시 이름이 앞에 붙으면 마지막 낱말을 먼저 찾아 왕복을 줄인다.
        int space = searchTerm.lastIndexOf(' ');
        if (space > 0) {
            candidates.add(searchTerm.substring(space + 1).strip());
        }
        candidates.add(searchTerm);
        // '난바역'의 위키백과 영어 제목은 'Namba Station'이라 결과 제목 'Namba'와 다르다. '역'을 뗀 이름도 찾는다.
        for (String candidate : List.copyOf(candidates)) {
            if (candidate.length() >= 2 && candidate.endsWith("역")) {
                candidates.add(candidate.substring(0, candidate.length() - 1).strip());
            }
        }
        return List.copyOf(candidates);
    }

    private static boolean containsHangul(String text) {
        return text != null && text.codePoints().anyMatch(character ->
                Character.UnicodeScript.of(character) == Character.UnicodeScript.HANGUL);
    }

    private <T> Optional<T> readCache(String key, TypeReference<T> type) {
        return cache == null ? Optional.empty() : cache.get(key, type);
    }

    private void writeCache(String key, Object value) {
        if (cache != null) {
            cache.put(key, value);
        }
    }

    private static String searchCacheKey(String scope, String city, Integer contentType, String query,
            Double latitude, Double longitude) {
        StringBuilder key = new StringBuilder("coldtrip:place:search:").append(scope).append(':')
                .append(city == null ? "-" : city).append(':')
                .append(contentType == null ? "-" : contentType).append(':')
                .append(compactName(query == null ? "" : query));
        if (latitude != null && longitude != null) {
            key.append(':').append(String.format(Locale.ROOT, "%.2f:%.2f", latitude, longitude));
        }
        return key.toString();
    }

    public List<PlaceSearchResult> nearby(double latitude, double longitude, String category) {
        if (category == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "장소 유형을 확인해 주세요.");
        validateCoordinates(latitude, longitude);
        List<PlaceSearchResult> googlePlaces = google.searchNearby(latitude, longitude, category);
        if (googlePlaces != null && !googlePlaces.isEmpty()) return googlePlaces;
        try {
            return geoapify.findNearby(latitude, longitude, category);
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode() == HttpStatus.BAD_REQUEST) throw exception;
            return List.of();
        }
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
        if (candidates.stream().noneMatch(matchesName)) {
            return List.of();
        }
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
        return localizeTitle(place, reference.title(), reference.koreanTitle());
    }

    private static PlaceSearchResult localizeTitle(PlaceSearchResult place, String sourceTitle, String koreanTitle) {
        if (!compactName(sourceTitle).equals(compactName(place.title()))) {
            return place;
        }
        return renamePlace(place, koreanTitle);
    }

    private static PlaceSearchResult renamePlace(PlaceSearchResult place, String title) {
        String originalTitle = place.title();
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
                address, place.externalId(), place.photo());
    }

    private static void validateCoordinates(Double latitude, Double longitude) {
        if (latitude == null && longitude == null) return;
        if (latitude == null || longitude == null || !Double.isFinite(latitude) || !Double.isFinite(longitude)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색 위치를 확인해 주세요.");
        }
    }
    private static String validateQuery(String query, int minLength) {
        String value = query.strip();
        int length = value.codePointCount(0, value.length());
        if (length < minLength || length > 120 || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어 길이와 형식을 확인해 주세요.");
        }
        return value;
    }

    private record DomesticRegion(int code, Pattern addressPattern) {
        DomesticRegion(int code, String areaName) {
            this(code, Pattern.compile(", (?:" + areaName + ")(?:특별시|광역시|특별자치시|특별자치도|도)?,"));
        }

        boolean contains(String address) {
            return address != null && addressPattern.matcher(address).find();
        }
    }
}
