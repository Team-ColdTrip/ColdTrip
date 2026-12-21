package com.ssafy.coldtrip.place.adapter;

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
}
