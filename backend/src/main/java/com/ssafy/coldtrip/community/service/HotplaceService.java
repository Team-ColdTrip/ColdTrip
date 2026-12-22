package com.ssafy.coldtrip.community.service;

import com.ssafy.coldtrip.community.dto.HotplaceDto;
import com.ssafy.coldtrip.community.mapper.HotplaceMapper;
import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class HotplaceService {
    private static final Pattern CITY = Pattern.compile("[A-Z][A-Z0-9_]{1,15}");
    private static final Pattern CATEGORY = Pattern.compile("[A-Z][A-Z0-9_]{1,23}");

    private final HotplaceMapper mapper;

    public HotplaceService(HotplaceMapper mapper) {
        this.mapper = mapper;
    }

    public List<HotplaceDto.Hotplace> list(String city, String category) {
        return mapper.list(normalizeOptional(city, CITY, "도시 코드를 확인해 주세요."),
                normalizeOptional(category, CATEGORY, "장소 유형을 확인해 주세요."));
    }

    public HotplaceDto.Hotplace find(long id) {
        HotplaceDto.Hotplace place = mapper.find(id);
        if (place == null) throw missing();
        return place;
    }

    @Transactional
    public HotplaceDto.Hotplace create(Principal user, HotplaceDto.Input body) {
        long memberId = owner(user);
        HotplaceDto.Input input = validate(body);
        mapper.insert(memberId, input.cityCode(), input.title(), input.description(), input.category(),
                input.lat(), input.lng(), input.imageUrl());
        return find(mapper.lastId());
    }

    @Transactional
    public HotplaceDto.Hotplace update(Principal user, long id, HotplaceDto.Input body) {
        long memberId = owner(user);
        HotplaceDto.Hotplace existing = find(id);
        if (existing.memberId() != memberId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "본인이 등록한 핫플레이스만 변경할 수 있어요.");
        }
        HotplaceDto.Input input = validate(body);
        if (mapper.update(id, memberId, input.cityCode(), input.title(), input.description(), input.category(),
                input.lat(), input.lng(), input.imageUrl()) != 1) {
            throw missing();
        }
        return find(id);
    }

    @Transactional
    public void delete(Principal user, long id) {
        long memberId = owner(user);
        HotplaceDto.Hotplace existing = find(id);
        if (existing.memberId() != memberId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "본인이 등록한 핫플레이스만 삭제할 수 있어요.");
        }
        if (mapper.delete(id, memberId) != 1) throw missing();
    }

    private static HotplaceDto.Input validate(HotplaceDto.Input body) {
        if (body == null) throw invalid();
        String city = normalizeRequired(body.cityCode(), CITY, "도시 코드를 확인해 주세요.");
        String title = required(body.title(), "장소 이름을 확인해 주세요.");
        if (title.length() > 180) throw invalid();
        String description = body.description() == null ? null : body.description().strip();
        if (description != null && description.length() > 2000) throw invalid();
        String category = normalizeRequired(body.category(), CATEGORY, "장소 유형을 확인해 주세요.");
        Double lat = body.lat();
        Double lng = body.lng();
        if (lat == null || lng == null || !Double.isFinite(lat) || !Double.isFinite(lng)
                || Math.abs(lat) > 90 || Math.abs(lng) > 180) throw invalid();
        String imageUrl = body.imageUrl() == null || body.imageUrl().isBlank() ? null : body.imageUrl().strip();
        if (imageUrl != null && (imageUrl.length() > 2048 || !safeImageUrl(imageUrl))) throw invalid();
        return new HotplaceDto.Input(city, title, description, category, lat, lng, imageUrl);
    }

    private static String normalizeOptional(String value, Pattern pattern, String message) {
        if (value == null || value.isBlank()) return null;
        return normalizeRequired(value, pattern, message);
    }

    private static String normalizeRequired(String value, Pattern pattern, String message) {
        if (value == null || value.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        String normalized = value.strip().toUpperCase(Locale.ROOT);
        if (!pattern.matcher(normalized).matches()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        return normalized;
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        return value.strip();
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

    private static long owner(Principal user) {
        try {
            long id = user == null ? 0 : Long.parseLong(user.getName());
            if (id > 0) return id;
        } catch (NumberFormatException ignored) { /* Invalid principal is unauthenticated. */ }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요해요.");
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "핫플레이스 정보를 확인해 주세요.");
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "핫플레이스를 찾을 수 없어요.");
    }
}
