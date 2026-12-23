package com.ssafy.coldtrip.place.service;

import java.time.Duration;
import java.util.List;

import com.ssafy.coldtrip.place.dto.PlaceSearchResult;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlaceSearchCacheTest {
    private static final TypeReference<List<PlaceSearchResult>> RESULT_LIST = new TypeReference<>() { };
    private final ObjectMapper json = new ObjectMapper();
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final PlaceSearchCache cache = new PlaceSearchCache(redis, json);

    PlaceSearchCacheTest() {
        when(redis.opsForValue()).thenReturn(values);
    }

    @Test
    void roundTripsSearchResultsThroughRedis() {
        List<PlaceSearchResult> results = List.of(new PlaceSearchResult(null, "난바", "ATTRACTION", 34.6657, 135.5010,
                "GOOGLE_PLACES", "난바, Chuo Ward, Osaka", "namba"));
        when(values.get("k")).thenReturn(null);
        assertTrue(cache.get("k", RESULT_LIST).isEmpty());

        cache.put("k", results);
        verify(values).set(eq("k"), any(String.class), eq(PlaceSearchCache.TTL));

        when(values.get("k")).thenReturn(json.writeValueAsString(results));
        assertEquals(results, cache.get("k", RESULT_LIST).orElseThrow());
    }

    @Test
    void treatsRedisFailuresAsCacheMiss() {
        when(values.get("k")).thenThrow(new IllegalStateException("redis down"));
        doThrow(new IllegalStateException("redis down")).when(values).set(any(String.class), any(String.class),
                any(Duration.class));

        assertTrue(cache.get("k", RESULT_LIST).isEmpty());
        cache.put("k", List.of());
    }
}
