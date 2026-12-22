package com.ssafy.coldtrip.place;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import com.ssafy.coldtrip.community.mapper.ReviewMapper;
import com.ssafy.coldtrip.place.dto.PlaceAssessment;
import com.ssafy.coldtrip.place.dto.PlaceDetail;
import com.ssafy.coldtrip.place.dto.PlaceResolveRequest;
import com.ssafy.coldtrip.place.mapper.PlaceMapper;
import com.ssafy.coldtrip.place.service.PlaceAssessmentService;
import com.ssafy.coldtrip.place.service.PlaceDetailService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class PlaceDetailServiceTest {
    private final PlaceMapper places = mock(PlaceMapper.class);
    private final ReviewMapper reviews = mock(ReviewMapper.class);
    private final PlaceAssessmentService assessments = mock(PlaceAssessmentService.class);
    private final PlaceDetailService service = new PlaceDetailService(places, reviews, assessments);
    private final PlaceMapper.PlaceRow row = new PlaceMapper.PlaceRow(7, "TOUR_API", "123", "BUSAN",
            "해운대", "ATTRACTION", "GENERAL", 35.1, 129.1, "부산 해운대구", "https://example.com/photo.jpg");

    @Test
    void returnsRealPlaceDetailWithPhotoAndAssessment() {
        when(places.findByPlaceKey("TOUR_API:123")).thenReturn(row);
        when(reviews.stats(7)).thenReturn(new ReviewDto.Stats(3, 1, 4.5));
        PlaceDetail detail = service.detail("TOUR_API:123");

        assertThat(detail.placeId()).isEqualTo("TOUR_API:123");
        assertThat(detail.photo().url()).isEqualTo("https://example.com/photo.jpg");
        assertThat(detail.reviewStats().count()).isEqualTo(3);
        assertThat(detail.assessment().level()).isEqualTo("CAUTION");
        assertThat(detail.assessment().source()).isEqualTo("RULE");
        verify(assessments, never()).assess(any(), any(), any());
        verify(reviews, never()).recentContents(7, 5);
    }

    @Test
    void summarizesRecentReviewsOnlyForAssessmentRequest() {
        when(places.findByPlaceKey("TOUR_API:123")).thenReturn(row);
        when(reviews.stats(7)).thenReturn(new ReviewDto.Stats(3, 1, 4.5));
        var snippets = List.of("냉장고 문 쪽에 보관했어요");
        var stats = new PlaceDetail.ReviewStats(3, 1, 4.5);
        var result = new PlaceAssessment("CAUTION", "주의", "요약", List.of("주의 제보 1건"), "AI");
        when(reviews.recentContents(7, 5)).thenReturn(snippets);
        when(assessments.assess(row, stats, snippets)).thenReturn(result);

        assertThat(service.assessment("TOUR_API:123")).isEqualTo(result);
    }

    @Test
    void resolvesSearchResultIntoSpot() {
        when(places.lastId()).thenReturn(7L);
        when(places.findByPlaceKey("GEOAPIFY:abc")).thenReturn(null).thenReturn(new PlaceMapper.PlaceRow(7, "GEOAPIFY", "abc",
                "TOKYO", "도쿄 타워", "ATTRACTION", "GENERAL", 35.6, 139.7, "도쿄", null));
        when(reviews.stats(7)).thenReturn(new ReviewDto.Stats(0, 0, null));

        PlaceDetail detail = service.resolve(new PlaceResolveRequest("geoapify", "abc", " 도쿄 타워 ", null,
                "attraction", "tokyo", "도쿄", 35.6, 139.7, null));

        verify(places).upsert("GEOAPIFY", "abc", "TOKYO", "도쿄 타워", "ATTRACTION", "GENERAL",
                35.6, 139.7, "도쿄", null);
        assertThat(detail.placeId()).isEqualTo("GEOAPIFY:abc");
    }

    @Test
    void resolvesCustomPlaceWithUserSelectedCoordinates() {
        PlaceMapper.PlaceRow custom = new PlaceMapper.PlaceRow(8, "CUSTOM", "custom-one", "ETC",
                "직접 지정한 장소", "FOOD", "FOOD", 35.2, 129.2, "지도에서 지정", null);
        when(places.findByPlaceKey("CUSTOM:custom-one")).thenReturn(null).thenReturn(custom);
        when(places.lastId()).thenReturn(8L);

        PlaceDetail detail = service.resolve(new PlaceResolveRequest("CUSTOM", "custom-one", "직접 지정한 장소",
                "FOOD", "FOOD", "ETC", "지도에서 지정", 35.2, 129.2, null));

        verify(places).upsert("CUSTOM", "custom-one", "ETC", "직접 지정한 장소", "FOOD", "FOOD",
                35.2, 129.2, "지도에서 지정", null);
        assertThat(detail.placeId()).isEqualTo("CUSTOM:custom-one");
    }

    @Test
    void storesGooglePlaceIdAsStableBoundedId() throws Exception {
        String rawId = "google.place/외부:id".repeat(12);
        String expected = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(rawId.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        PlaceMapper.PlaceRow google = new PlaceMapper.PlaceRow(9, "GOOGLE_PLACES", expected, "TOKYO",
                "도쿄타워", "ATTRACTION", "ATTRACTION", 35.6, 139.7, "도쿄", null);
        when(places.findByPlaceKey("GOOGLE_PLACES:" + expected)).thenReturn(null).thenReturn(google);
        when(places.lastId()).thenReturn(9L);

        PlaceDetail detail = service.resolve(new PlaceResolveRequest("GOOGLE_PLACES", rawId, "도쿄타워",
                "ATTRACTION", "ATTRACTION", "TOKYO", "도쿄", 35.6, 139.7, null));

        verify(places).upsert("GOOGLE_PLACES", expected, "TOKYO", "도쿄타워", "ATTRACTION", "ATTRACTION",
                35.6, 139.7, "도쿄", null);
        assertThat(detail.externalId()).hasSize(64);
    }
    @Test
    void rejectsUnsupportedSourceAndMissingPlace() {
        assertThat(assertThrows(ResponseStatusException.class,
                () -> service.resolve(new PlaceResolveRequest("UNKNOWN", "abc", "장소", null, null,
                        "TOKYO", null, 35.0, 139.0, null))).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(assertThrows(ResponseStatusException.class, () -> service.detail("missing")).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void returnsExistingPlaceWithoutOverwritingPublicSpotData() {
        PlaceMapper.PlaceRow preset = new PlaceMapper.PlaceRow(9, "REVIEW_PRESET", "tyo-haneda", "TOKYO",
                "하네다 공항", "AIRPORT", "REVIEW_ONLY", 35.55, 139.78, "도쿄 하네다", null);
        when(places.findByPlaceKey("tyo-haneda")).thenReturn(preset);
        when(reviews.stats(9)).thenReturn(new ReviewDto.Stats(0, 0, null));

        PlaceDetail detail = service.resolve(new PlaceResolveRequest("REVIEW_PRESET", "tyo-haneda", "덮어쓰기 시도",
                null, "AIRPORT", "TOKYO", "변조 주소", 0.0, 0.0, "https://evil.example/x.jpg"));

        verify(places, never()).upsert(any(), any(), any(), any(), any(), any(), anyDouble(), anyDouble(), any(), any());
        assertThat(detail.title()).isEqualTo("하네다 공항");
        assertThat(detail.lat()).isEqualTo(35.55);
    }
}
