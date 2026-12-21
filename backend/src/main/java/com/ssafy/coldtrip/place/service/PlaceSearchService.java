package com.ssafy.coldtrip.place.service;

import com.ssafy.coldtrip.place.adapter.TourApiPlaceClient;
import com.ssafy.coldtrip.place.dto.PlaceSearchResult;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PlaceSearchService {
    private static final Map<String, Integer> DOMESTIC_REGION_CODES = Map.ofEntries(
            Map.entry("SEOUL", 11), Map.entry("BUSAN", 26), Map.entry("DAEGU", 27),
            Map.entry("INCHEON", 28), Map.entry("GWANGJU", 29), Map.entry("DAEJEON", 30),
            Map.entry("ULSAN", 31), Map.entry("SEJONG", 36), Map.entry("GYEONGGI", 41),
            Map.entry("CHUNGBUK", 43), Map.entry("CHUNGNAM", 44), Map.entry("JEONNAM", 46),
            Map.entry("GYEONGBUK", 47), Map.entry("GYEONGNAM", 48), Map.entry("JEJU", 50),
            Map.entry("GANGWON", 51), Map.entry("JEONBUK", 52));

    private final TourApiPlaceClient tourApi;

    public PlaceSearchService(TourApiPlaceClient tourApi) {
        this.tourApi = tourApi;
    }

    public List<PlaceSearchResult> local(String city, Integer contentType, String query) {
        String cityCode = city == null ? null : city.strip().toUpperCase(Locale.ROOT);
        if (cityCode != null && !cityCode.matches("[A-Z][A-Z0-9_]{1,15}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색 지역을 확인해 주세요.");
        }
        if (contentType != null && (contentType < 1 || contentType > 65535)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "관광 유형을 확인해 주세요.");
        }

        String searchTerm = query == null ? null : query.strip();
        if (searchTerm != null && (searchTerm.isEmpty() || searchTerm.codePointCount(0, searchTerm.length()) > 120
                || searchTerm.codePoints().anyMatch(Character::isISOControl))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어 길이와 형식을 확인해 주세요.");
        }
        Integer regionCode = cityCode == null ? null : DOMESTIC_REGION_CODES.get(cityCode);
        if (cityCode != null && regionCode == null) {
            return List.of();
        }
        return tourApi.search(regionCode, contentType, searchTerm);
    }
}
