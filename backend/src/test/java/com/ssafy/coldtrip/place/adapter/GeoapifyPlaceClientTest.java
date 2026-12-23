package com.ssafy.coldtrip.place.adapter;

import java.util.Set;

import com.ssafy.coldtrip.place.adapter.GeoapifyPlaceClient.PlaceDetails;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeoapifyPlaceClientTest {
    private final RestClient.Builder builder = RestClient.builder().baseUrl("https://geoapify.example.test");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GeoapifyPlaceClient client = new GeoapifyPlaceClient(builder.build(), "example-key");

    @Test
    void mapsNameAddressAndCoordinatesAndIgnoresInvalidCoordinates() {
        server.expect(queryParam("text", "Hakata%20%26%20Hotel%20%2B%20Annex"))
                .andExpect(queryParam("lang", "ko")).andRespond(withSuccess("""
                {"results":[
                    {"place_id":"one","name":"Hotel","formatted":"Hotel, Hakata","lat":33.59,"lon":130.42},
                    {"place_id":"two","formatted":"Bad result","lat":100,"lon":181}
                ]}
                """, MediaType.APPLICATION_JSON));
        assertThat(client.search("Hakata & Hotel + Annex")).singleElement().satisfies(place -> {
            assertThat(place.title()).isEqualTo("Hotel");
            assertThat(place.address()).isEqualTo("Hotel, Hakata");
            assertThat(place.lat()).isEqualTo(33.59);
            assertThat(place.lng()).isEqualTo(130.42);
            assertThat(place.externalId()).isEqualTo("one");
            assertThat(place.placeId()).isNull();
        });
        server.verify();
    }

    @Test
    void resolvesWikipediaArticleAndNameFromExactPlaceDetails() {
        server.expect(queryParam("id", "51ab12")).andExpect(queryParam("features", "details"))
                .andRespond(withSuccess("""
                        {"features":[{"properties":{"feature_type":"details","name":"Tokyo Tower","datasource":{
                          "sourcename":"openstreetmap","raw":{"wikipedia":"en:Tokyo Tower","name":"東京タワー"}
                        }}}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.placeDetails(Set.of("51ab12")))
                .containsOnlyKeys("51ab12").containsEntry("51ab12", new PlaceDetails("en:Tokyo Tower", "Tokyo Tower"));
        server.verify();
    }

    @Test
    void fallsBackToTheOpenStreetMapNameWhenThePlaceHasNoName() {
        server.expect(queryParam("id", "51ab34")).andRespond(withSuccess("""
                {"features":[{"properties":{"feature_type":"details","datasource":{
                  "sourcename":"openstreetmap","raw":{"name":"에펠탑"}
                }}}]}
                """, MediaType.APPLICATION_JSON));

        assertThat(client.placeDetails(Set.of("51ab34")))
                .containsEntry("51ab34", new PlaceDetails("", "에펠탑"));
        server.verify();
    }

    @Test
    void keepsPlaceDetailsOptionalWhenPlaceDetailsFail() {
        server.expect(queryParam("id", "51ab12")).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(client.placeDetails(Set.of("51ab12"))).isEmpty();
        server.verify();
    }

    @Test
    void returnsEmptyListWhenThereAreNoMatches() {
        server.expect(queryParam("text", "Unknown")).andRespond(withSuccess("""
                {"results":[]}
                """, MediaType.APPLICATION_JSON));
        assertThat(client.search("Unknown")).isEmpty();
        server.verify();
    }

    @Test
    void handlesProviderFailureWithoutExposingItsRequestUrl() {
        server.expect(queryParam("text", "Paris")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThatExceptionOfType(ResponseStatusException.class).isThrownBy(() -> client.search("Paris"))
                .satisfies(error -> {
                    assertThat(error.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(error.getCause()).isNull();
                    assertThat(error.getMessage()).doesNotContain("example-key");
                });
        server.verify();
    }
    @Test
    void findsNearbyPlacesWithSupportedCategories() {
        server.expect(queryParam("categories", "tourism,leisure.park"))
                .andExpect(queryParam("limit", "12"))
                .andRespond(withSuccess("""
                        {"features":[{"properties":{"place_id":"tokyo-tower","name":"도쿄타워",
                          "formatted":"도쿄 미나토구","country_code":"jp","lat":35.6586,"lon":139.7454}}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.findNearby(35.6586, 139.7454, "ATTRACTION")).singleElement().satisfies(place -> {
            assertThat(place.title()).isEqualTo("도쿄타워");
            assertThat(place.category()).isEqualTo("ATTRACTION");
        });
        server.verify();
    }
}
