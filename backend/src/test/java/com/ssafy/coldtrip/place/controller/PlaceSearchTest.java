package com.ssafy.coldtrip.place.controller;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.ssafy.coldtrip.place.adapter.GeoapifyPlaceClient;
import com.ssafy.coldtrip.place.adapter.GooglePlacesClient;
import com.ssafy.coldtrip.place.adapter.GeoapifyPlaceClient.PlaceDetails;
import com.ssafy.coldtrip.place.adapter.PlacePhotoClient;
import com.ssafy.coldtrip.place.adapter.TourApiPlaceClient;
import com.ssafy.coldtrip.place.adapter.WikipediaPlaceClient;
import com.ssafy.coldtrip.place.adapter.WikipediaPlaceClient.PlaceReference;
import com.ssafy.coldtrip.place.adapter.WikipediaPlaceClient.TitlePair;
import com.ssafy.coldtrip.place.dto.PlacePhoto;
import com.ssafy.coldtrip.place.dto.PlaceSearchResult;
import com.ssafy.coldtrip.place.service.PlaceDetailService;
import com.ssafy.coldtrip.place.service.PlaceSearchService;
import com.ssafy.coldtrip.place.service.PlaceWeatherService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PlaceSearchTest {
    private final TourApiPlaceClient tourApi = mock(TourApiPlaceClient.class);
    private final GeoapifyPlaceClient geoapify = mock(GeoapifyPlaceClient.class);
    private final GooglePlacesClient google = mock(GooglePlacesClient.class);
    private final WikipediaPlaceClient wikipedia = mock(WikipediaPlaceClient.class);
    private final PlacePhotoClient photos = mock(PlacePhotoClient.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new PlaceController(new PlaceSearchService(tourApi, geoapify, wikipedia, photos, google),
                    mock(PlaceDetailService.class), mock(PlaceWeatherService.class)))
            .setControllerAdvice(new PlaceErrorHandler())
            .build();

    @Test
    void returnsPhotosByGeoapifyPlaceId() throws Exception {
        var details = Map.of("51ab34", new PlaceDetails("en:Tokyo Tower", "Tokyo Tower"));
        when(geoapify.placeDetails(Set.of("51ab12", "51ab34"))).thenReturn(details);
        when(photos.find(details)).thenReturn(Map.of(
                "51ab34", new PlacePhoto("https://upload.wikimedia.org/photo.jpg", "WIKIPEDIA",
                        "https://en.wikipedia.org/wiki/Tokyo_Tower", "Example", "CC BY-SA 4.0",
                        "https://creativecommons.org/licenses/by-sa/4.0/")));

        mvc.perform(get("/api/v1/places/photos").param("placeIds", "51ab12,51ab34"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data['51ab12']").doesNotExist())
                .andExpect(jsonPath("$.data['51ab34'].license").value("CC BY-SA 4.0"));
    }

    @Test
    void rejectsInvalidPlaceIdsWithoutAnExternalCall() throws Exception {
        mvc.perform(get("/api/v1/places/photos").param("placeIds", "invalid-id"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION_FAILED"));
        verifyNoInteractions(geoapify, photos);
    }

    @Test
    void forwardsDomesticFiltersAndReturnsTourApiIdentity() throws Exception {
        when(tourApi.search(26, 12, "해운대")).thenReturn(List.of(
                new PlaceSearchResult(null, "해운대", null, 35, 129, "TOUR_API", null, "123")));
        mvc.perform(get("/api/v1/places").param("city", "busan").param("contentType", "12").param("q", "해운대"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].externalId").value("123"))
                .andExpect(jsonPath("$.data[0].source").value("TOUR_API"));
    }

    @Test
    void usesTourApiAloneWhenThePlaceNameMatchesAfterNormalization() throws Exception {
        when(tourApi.search(26, null, "해운대 해수욕장")).thenReturn(List.of(
                new PlaceSearchResult(null, "해운대해수욕장", null, 35.159, 129.160,
                        "TOUR_API", "부산광역시 해운대구", "beach")));

        mvc.perform(get("/api/v1/places").param("city", "BUSAN").param("q", "해운대 해수욕장"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].externalId").value("beach"));
        verifyNoInteractions(geoapify, wikipedia);
    }

    @Test
    void addsTheVerifiedRailwayBeforeTourApiResultsInTheRequestedRegion() throws Exception {
        when(tourApi.search(26, null, "부산역")).thenReturn(List.of(
                new PlaceSearchResult(null, "부산역 식당가", null, 35.115, 129.041,
                        "TOUR_API", "부산광역시 동구 중앙대로", "food")));
        PlaceSearchResult station = new PlaceSearchResult(null, "부산", null, 35.116, 129.043,
                "GEOAPIFY", "부산, 중앙대로214번길, 부산광역시, 대한민국", "railway");
        when(geoapify.searchDomestic("부산역")).thenReturn(List.of(station,
                new PlaceSearchResult(null, "부산역", null, 37.55, 126.97,
                        "GEOAPIFY", "부산역, 서울특별시, 대한민국", "wrong-region")));
        when(geoapify.findRailwaysNear(station.lat(), station.lng())).thenReturn(List.of(station));

        mvc.perform(get("/api/v1/places").param("city", "BUSAN").param("q", "부산역"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("부산역"))
                .andExpect(jsonPath("$.data[0].externalId").value("railway"))
                .andExpect(jsonPath("$.data[1].externalId").value("food"))
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    void retainsTourApiResultsWhenTheDomesticSupplementFails() throws Exception {
        when(tourApi.search(null, null, "서울역")).thenReturn(List.of(
                new PlaceSearchResult(null, "서울역 상점", null, 37.55, 126.97,
                        "TOUR_API", "서울특별시 용산구", "shop")));
        when(geoapify.searchDomestic("서울역"))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));

        mvc.perform(get("/api/v1/places").param("q", "서울역"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].externalId").value("shop"));
    }

    @Test
    void returnsEmptyListForAnUnmatchedSearch() throws Exception {
        when(geoapify.search("Paris")).thenReturn(List.of());
        mvc.perform(get("/api/v1/places/autocomplete").param("q", "Paris"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
    }

    @ParameterizedTest
    @CsvSource({
        "오사카성, 오사카성;오사카 성",
        "방콕 왕궁, 방콕 왕궁",
        "에펠탑, 에펠탑"
    })
    void searchesGeoapifyWithTheOriginalKoreanQuery(String query, String expectedTitle) throws Exception {
        when(geoapify.search(query)).thenReturn(List.of(
                new PlaceSearchResult(null, expectedTitle, null, 33.59, 130.42,
                        "GEOAPIFY", "Address", "landmark")));

        mvc.perform(get("/api/v1/places/autocomplete").param("q", query))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value(expectedTitle));
        verifyNoInteractions(wikipedia);
    }

    @Test
    void retriesGeoapifyWithALiveReferenceWhenNoTitleMatches() throws Exception {
        when(geoapify.search("도쿄역")).thenReturn(List.of(
                new PlaceSearchResult(null, "도쿄역 남출입구", null, 35.68, 139.76, "GEOAPIFY", "도쿄", "entrance")));
        when(wikipedia.findPlace("도쿄역"))
                .thenReturn(Optional.of(new PlaceReference("Tokyo Station", "도쿄역", 35.68, 139.76)));
        PlaceSearchResult hotel = new PlaceSearchResult(null, "Tokyo Station Hotel", null, 35.68, 139.76,
                "GEOAPIFY", "Tokyo Station Hotel, 일본", "hotel");
        when(geoapify.searchNear("Tokyo Station", 35.68, 139.76)).thenReturn(List.of(
                hotel));
        when(geoapify.geocodeNear("Tokyo Station", 35.68, 139.76)).thenReturn(List.of(
                hotel,
                new PlaceSearchResult(null, "Tokyo Station", null, 35.681, 139.76,
                        "GEOAPIFY", "Tokyo Station, 일본", "station")));

        mvc.perform(get("/api/v1/places/autocomplete").param("q", "도쿄역"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("도쿄역"))
                .andExpect(jsonPath("$.data[0].address").value("도쿄역, 일본"));
    }

    @Test
    void retainsOriginalCandidatesWhenTheReferenceSearchFails() throws Exception {
        when(geoapify.search("런던 타워 브리지")).thenReturn(List.of(
                new PlaceSearchResult(null, "타워 브리지", null, 51.506, -0.075, "GEOAPIFY", "런던", "bridge")));
        when(wikipedia.findPlace("런던 타워 브리지"))
                .thenReturn(Optional.of(new PlaceReference("Tower Bridge", "타워 브리지", 51.506, -0.075)));
        when(geoapify.searchNear("Tower Bridge", 51.506, -0.075))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));

        mvc.perform(get("/api/v1/places/autocomplete").param("q", "런던 타워 브리지"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].externalId").value("bridge"));
    }

    @Test
    void doesNotReplaceOriginalCandidatesWithUnrelatedNearbyPlaces() throws Exception {
        String query = "도쿄 역";
        PlaceSearchResult entrance = new PlaceSearchResult(null, "도쿄역 남출입구", null, 35.68, 139.76,
                "GEOAPIFY", "도쿄", "entrance");
        PlaceSearchResult hotel = new PlaceSearchResult(null, "Tokyo Station Hotel", null, 35.68, 139.76,
                "GEOAPIFY", "Tokyo Station Hotel, 일본", "hotel");
        when(geoapify.search(query)).thenReturn(List.of(entrance));
        when(wikipedia.findPlace(query)).thenReturn(Optional.of(new PlaceReference("Tokyo Station", "도쿄역", 35.68, 139.76)));
        when(geoapify.searchNear("Tokyo Station", 35.68, 139.76)).thenReturn(List.of(hotel));
        when(geoapify.geocodeNear("Tokyo Station", 35.68, 139.76)).thenReturn(List.of(hotel));

        mvc.perform(get("/api/v1/places/autocomplete").param("q", query))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].externalId").value("entrance"))
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void localizesHakataStationRoadNamesAndPreservesPostalCodes() throws Exception {
        when(geoapify.search("하카타역")).thenReturn(List.of(
                new PlaceSearchResult(null, "하카타 역", null, 33.590, 130.420, "GEOAPIFY",
                        "하카타 역, 博多駅中央街７号線, 하카타구, 후쿠오카시, Fukuoka Prefecture 812-0012, 일본", "west"),
                new PlaceSearchResult(null, "하카타 역", null, 33.589, 130.421, "GEOAPIFY",
                        "하카타 역, 博多駅中央街２号線, 하카타구, 후쿠오카시, Fukuoka Prefecture 812-0012, 일본", "east")));

        mvc.perform(get("/api/v1/places/autocomplete").param("q", "하카타역"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].address")
                        .value("하카타 역, 하카타역 주오가이 7호선, 하카타구, 후쿠오카시, 후쿠오카현 812-0012, 일본"))
                .andExpect(jsonPath("$.data[1].address")
                        .value("하카타 역, 하카타역 주오가이 2호선, 하카타구, 후쿠오카시, 후쿠오카현 812-0012, 일본"));
    }

    @Test
    void ranksFukuokaAirportAheadOfShopsAndPreservesTheOtherResults() throws Exception {
        when(geoapify.search("후쿠오카 공항")).thenReturn(List.of(
                new PlaceSearchResult(null, "FUKUOKA AIRPORT DUTY FREE SHOP", null, 33.585, 130.445,
                        "GEOAPIFY", "Fukuoka, Japan", "shop"),
                new PlaceSearchResult(null, "Fukuoka Airport Domestic Terminal", null, 33.597, 130.449,
                        "GEOAPIFY", "Fukuoka, Japan", "terminal"),
                new PlaceSearchResult(null, "후쿠오카공항", null, 33.582, 130.447,
                        "GEOAPIFY", "후쿠오카공항, 半道橋ランプ入口, 하카타구, 후쿠오카시, Fukuoka Prefecture 812-0897, 일본",
                        "airport")));

        mvc.perform(get("/api/v1/places/autocomplete").param("q", "후쿠오카 공항"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].externalId").value("airport"))
                .andExpect(jsonPath("$.data[0].address")
                        .value("후쿠오카공항, 한미치바시 램프 입구, 하카타구, 후쿠오카시, 후쿠오카현 812-0897, 일본"))
                .andExpect(jsonPath("$.data[1].externalId").value("shop"))
                .andExpect(jsonPath("$.data[1].address").value("Fukuoka, Japan"))
                .andExpect(jsonPath("$.data[2].externalId").value("terminal"));
    }

    @Test
    void keepsLocalResultsAvailableWhenGeoapifyFails() throws Exception {
        String query = "해운대";
        when(tourApi.search(null, null, query)).thenReturn(List.of(
                new PlaceSearchResult(null, query, null, 35, 129, "TOUR_API", null, "123")));
        when(geoapify.search(query)).thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));

        mvc.perform(get("/api/v1/places/autocomplete").param("q", query))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("ERR_SERVICE_UNAVAILABLE"));
        mvc.perform(get("/api/v1/places").param("q", query))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value(query));
    }

    @Test
    void rejectsInvalidParametersBeforeSearching() throws Exception {
        mvc.perform(get("/api/v1/places").param("city", "invalid city"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ERR_VALIDATION_FAILED"));
        mvc.perform(get("/api/v1/places/autocomplete").param("q", " "))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(tourApi, geoapify, wikipedia);
    }

    @Test
    void restoresKoreanTitleWhenGoogleReturnsOnlyEnglishNames() throws Exception {
        when(google.searchText("난바", null, null)).thenReturn(List.of(
                new PlaceSearchResult(null, "Namba", "ATTRACTION", 34.6657, 135.5010,
                        "GOOGLE_PLACES", "Namba, Chuo Ward, Osaka, 542-0076 일본", "namba")));
        when(wikipedia.findTitles("난바")).thenReturn(Optional.of(new TitlePair("Namba", "난바")));

        mvc.perform(get("/api/v1/places/autocomplete").param("q", "난바"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("난바"))
                .andExpect(jsonPath("$.data[0].address").value("난바, Chuo Ward, Osaka, 542-0076 일본"));
    }

    @Test
    void restoresKoreanTitleFromLastWordOfCityPrefixedQuery() throws Exception {
        when(google.searchText("오사카 난바", 34.6937, 135.5023)).thenReturn(List.of(
                new PlaceSearchResult(null, "Namba", "ATTRACTION", 34.6657, 135.5010,
                        "GOOGLE_PLACES", "Namba, Chuo Ward, Osaka, 542-0076 일본", "namba")));
        when(wikipedia.findTitles("오사카 난바")).thenReturn(Optional.empty());
        when(wikipedia.findTitles("난바")).thenReturn(Optional.of(new TitlePair("Namba", "난바")));

        mvc.perform(get("/api/v1/places/autocomplete").param("q", "오사카 난바")
                        .param("lat", "34.6937").param("lng", "135.5023"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("난바"));
    }

    @Test
    void keepsGoogleResultsWhenTheTitleIsAlreadyKorean() throws Exception {
        when(google.searchText("도톤보리", null, null)).thenReturn(List.of(
                new PlaceSearchResult(null, "도톤보리", "ATTRACTION", 34.6687, 135.5013,
                        "GOOGLE_PLACES", "일본 오사카부 오사카시 주오구 도톤보리", "dotonbori")));

        mvc.perform(get("/api/v1/places/autocomplete").param("q", "도톤보리"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("도톤보리"));
        verifyNoInteractions(wikipedia);
    }

    @Test
    void restoresKoreanTitleForStationQueryWithoutSuffix() throws Exception {
        when(google.searchText("난바역", null, null)).thenReturn(List.of(
                new PlaceSearchResult(null, "Namba", "ATTRACTION", 34.6657, 135.5010,
                        "GOOGLE_PLACES", "Namba, Chuo Ward, Osaka, 542-0076 일본", "namba")));
        when(wikipedia.findTitles("난바역")).thenReturn(Optional.of(new TitlePair("Namba Station", "난바역")));
        when(wikipedia.findTitles("난바")).thenReturn(Optional.of(new TitlePair("Namba", "난바")));

        mvc.perform(get("/api/v1/places/autocomplete").param("q", "난바역"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("난바"));
    }
}
