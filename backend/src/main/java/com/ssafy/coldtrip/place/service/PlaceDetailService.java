package com.ssafy.coldtrip.place.service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import com.ssafy.coldtrip.community.mapper.ReviewMapper;
import com.ssafy.coldtrip.place.dto.PlaceAssessment;
import com.ssafy.coldtrip.place.dto.PlaceDetail;
import com.ssafy.coldtrip.place.dto.PlacePhoto;
import com.ssafy.coldtrip.place.dto.PlaceResolveRequest;
import com.ssafy.coldtrip.place.mapper.PlaceMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PlaceDetailService {
    private static final Set<String> SOURCES = Set.of("TOUR_API", "GEOAPIFY", "GOOGLE_PLACES", "CUSTOM", "PRESET", "REVIEW_PRESET", "SEED");
    private static final int RECENT_REVIEW_LIMIT = 5;
    private static final java.util.regex.Pattern CITY_CODE = java.util.regex.Pattern.compile("[A-Z][A-Z0-9_]{1,15}");
    private static final java.util.regex.Pattern EXTERNAL_ID = java.util.regex.Pattern.compile("[A-Za-z0-9._-]{1,80}");

    private final PlaceMapper places;
    private final ReviewMapper reviews;
    private final PlaceAssessmentService assessments;

    public PlaceDetailService(PlaceMapper places, ReviewMapper reviews, PlaceAssessmentService assessments) {
        this.places = places;
        this.reviews = reviews;
        this.assessments = assessments;
    }

    public PlaceDetail detail(String placeId) {
        return detail(findPlace(placeId));
    }

    public PlaceAssessment assessment(String placeId) {
        PlaceMapper.PlaceRow row = findPlace(placeId);
        return assessments.assess(row, reviewStats(row.id()), reviews.recentContents(row.id(), RECENT_REVIEW_LIMIT));
    }

    private PlaceMapper.PlaceRow findPlace(String placeId) {
        if (placeId == null || placeId.isBlank() || placeId.length() > 180) throw missing();
        PlaceMapper.PlaceRow row = places.findByPlaceKey(placeId.strip());
        if (row == null) throw missing();
        return row;
    }

    @Transactional
    public PlaceDetail resolve(PlaceResolveRequest request) {
        if (request == null) throw invalid();
        String source = normalizedSource(request.source());
        String rawExternalId = required(request.externalId(), null, "장소 ID를 확인해 주세요.");
        if (rawExternalId.length() > 512) throw invalid();
        String externalId = "GOOGLE_PLACES".equals(source)
                ? stableGoogleId(rawExternalId)
                : required(rawExternalId, EXTERNAL_ID, "장소 ID를 확인해 주세요.");
        String title = required(request.title(), null, "장소 이름을 확인해 주세요.");
        if (title.length() > 180) throw invalid();
        String cityCode = request.cityCode() == null ? "" : request.cityCode().strip().toUpperCase(Locale.ROOT);
        if (!CITY_CODE.matcher(cityCode).matches()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "도시 코드를 확인해 주세요.");
        Double lat = request.lat();
        Double lng = request.lng();
        if (lat == null || lng == null || !Double.isFinite(lat) || !Double.isFinite(lng)
                || Math.abs(lat) > 90 || Math.abs(lng) > 180) {
            throw invalid();
        }
        String address = trimToNull(request.address());
        if (address != null && address.length() > 255) throw invalid();
        String imageUrl = trimToNull(request.imageUrl());
        if (imageUrl != null && (imageUrl.length() > 2048 || !safeImageUrl(imageUrl))) throw invalid();
        String placeType = normalizePlaceType(request.placeType());
        String category = normalizeCategory(request.category());

        String key = placeKey(source, externalId);
        PlaceMapper.PlaceRow existing = places.findByPlaceKey(key);
        if (existing != null) {
            return detail(existing);
        }
        places.upsert(source, externalId, cityCode, title.strip(), placeType, category, lat, lng, address, imageUrl);
        Long id = places.lastId();
        PlaceMapper.PlaceRow row = id == null || id <= 0 ? null : places.findByPlaceKey(key);
        if (row == null) throw missing();
        return detail(row);
    }

    private PlaceDetail detail(PlaceMapper.PlaceRow row) {
        PlaceDetail.ReviewStats reviewStats = reviewStats(row.id());
        PlacePhoto photo = row.imageUrl() == null || row.imageUrl().isBlank()
                ? null
                : new PlacePhoto(row.imageUrl(), "STORED", null, null, null, null);
        return new PlaceDetail(placeKey(row.source(), row.sourceId()), row.id(), row.title(), row.cityCode(),
                row.placeType(), row.category(), row.address(), row.lat(), row.lng(), row.source(),
                row.sourceId(), row.imageUrl(), photo, PlaceAssessmentService.ruleBased(row, reviewStats),
                reviewStats);
    }

    private PlaceDetail.ReviewStats reviewStats(long spotId) {
        ReviewDto.Stats stats = reviews.stats(spotId);
        return stats == null
                ? new PlaceDetail.ReviewStats(0, 0, null)
                : new PlaceDetail.ReviewStats(stats.count(), stats.warningCount(), stats.averageRating());
    }

    private static String stableGoogleId(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("장소 ID를 정리할 수 없습니다.", exception);
        }
    }
    private static String normalizedSource(String value) {
        if (value == null) throw invalid();
        String source = value.strip().toUpperCase(Locale.ROOT);
        if (!SOURCES.contains(source)) throw invalid();
        return source;
    }

    private static String placeKey(String source, String sourceId) {
        if ("REVIEW_PRESET".equals(source) || "SEED".equals(source)) return sourceId;
        return source + ":" + sourceId;
    }

    private static String required(String value, java.util.regex.Pattern pattern, String message) {
        if (value == null || value.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        String stripped = value.strip();
        if (pattern != null && !pattern.matcher(stripped).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
        return stripped;
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) return null;
        return value.strip();
    }

    private static String normalizePlaceType(String value) {
        if (value == null || value.isBlank()) return "ATTRACTION";
        String normalized = value.strip().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]", "_");
        if (normalized.length() > 24) normalized = normalized.substring(0, 24);
        return normalized.isBlank() ? "ATTRACTION" : normalized;
    }

    private static String normalizeCategory(String value) {
        if (value == null || value.isBlank()) return "GENERAL";
        String normalized = value.strip().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]", "_");
        if (normalized.length() > 16) normalized = normalized.substring(0, 16);
        return normalized.isBlank() ? "GENERAL" : normalized;
    }

    private static boolean safeImageUrl(String value) {
        if (value.startsWith("/") && !value.startsWith("//") && !value.contains("\\")) return true;
        try {
            URI uri = URI.create(value);
            return "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "장소 정보를 확인해 주세요.");
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "장소를 찾을 수 없어요.");
    }
}
