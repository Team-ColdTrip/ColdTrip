package com.ssafy.coldtrip.place.adapter;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class TourApiPlaceClientTest {
    private static final String BASE_URL = "https://tour.example.test/B551011/KorService2";

    private final RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final TourApiPlaceClient client = new TourApiPlaceClient(builder.build(), "example%2Bkey%3D");

    @Test
    void searchesBusanByKeywordAndMapsTheProviderCoordinates() {
        server.expect(requestTo(startsWith(BASE_URL + "/searchKeyword2?")))
                .andExpect(queryParam("serviceKey", "example%2Bkey%3D"))
                .andExpect(queryParam("lDongRegnCd", "26"))
                .andExpect(queryParam("contentTypeId", "12"))
                .andExpect(queryParam("keyword", "%ED%95%B4%EC%9A%B4%EB%8C%80"))
                .andRespond(withSuccess("""
                        {"response":{"header":{"resultCode":"0000"},"body":{"totalCount":2,"items":{"item":[
                          {"contentid":"123","title":"해운대해수욕장","addr1":"부산광역시 해운대구",
                           "addr2":"우동","mapx":"129.1604","mapy":"35.1587"},
                          {"contentid":"456","title":"좌표 없는 장소","mapx":"0","mapy":"0"}
                        ]}}}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.search(26, 12, "해운대")).singleElement().satisfies(place -> {
            assertThat(place.title()).isEqualTo("해운대해수욕장");
            assertThat(place.address()).isEqualTo("부산광역시 해운대구 우동");
            assertThat(place.lat()).isEqualTo(35.1587);
            assertThat(place.lng()).isEqualTo(129.1604);
            assertThat(place.placeId()).isNull();
            assertThat(place.externalId()).isEqualTo("123");
            assertThat(place.source()).isEqualTo("TOUR_API");
        });
        server.verify();
    }

    @Test
    void listsPlacesWithoutAKeywordAndHandlesAnEmptyProviderResult() {
        server.expect(requestTo(startsWith(BASE_URL + "/areaBasedList2?")))
                .andExpect(queryParam("lDongRegnCd", "26"))
                .andRespond(withSuccess("""
                        {"response":{"header":{"resultCode":"0000"},"body":{"totalCount":0,"items":""}}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.search(26, null, null)).isEmpty();
        server.verify();
    }

    @Test
    void reportsAnUpstreamErrorEvenWhenTheProviderReturnsHttp200() {
        server.expect(requestTo(startsWith(BASE_URL + "/searchKeyword2?")))
                .andRespond(withSuccess("""
                        {"response":{"header":{"resultCode":"30","resultMsg":"SERVICE_KEY_IS_NOT_REGISTERED_ERROR"}}}
                        """, MediaType.APPLICATION_JSON));

        assertThatExceptionOfType(ResponseStatusException.class).isThrownBy(() -> client.search(null, null, "해운대"))
                .satisfies(error -> {
                    assertThat(error.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(error.getMessage()).doesNotContain("example", "SERVICE_KEY");
                });
        server.verify();
    }
}
