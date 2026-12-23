package com.ssafy.coldtrip.place.service;

import java.time.Duration;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/** 같은 검색어의 반복 조회를 짧게 캐시한다. Redis 장애는 캐시 미스로 처리한다. */
@Component
public class PlaceSearchCache {
    static final Duration TTL = Duration.ofMinutes(10);
    private static final Logger log = LoggerFactory.getLogger(PlaceSearchCache.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    public PlaceSearchCache(StringRedisTemplate redis, ObjectMapper json) {
        this.redis = redis;
        this.json = json;
    }

    public <T> Optional<T> get(String key, TypeReference<T> type) {
        try {
            String raw = redis.opsForValue().get(key);
            if (raw == null || raw.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(json.readValue(raw, type));
        } catch (RuntimeException exception) {
            log.warn("장소 검색 캐시를 읽지 못해 외부 조회로 진행합니다. reason={}", exception.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    public void put(String key, Object value) {
        try {
            redis.opsForValue().set(key, json.writeValueAsString(value), TTL);
        } catch (RuntimeException exception) {
            log.warn("장소 검색 캐시를 저장하지 못했습니다. reason={}", exception.getClass().getSimpleName());
        }
    }
}
