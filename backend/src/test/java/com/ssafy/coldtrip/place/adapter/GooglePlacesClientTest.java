package com.ssafy.coldtrip.place.adapter;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GooglePlacesClientTest {
    private final RestClient.Builder builder = RestClient.builder().baseUrl("https://places.example.test");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GooglePlacesClient client = new GooglePlacesClient(builder.build(), "test-key");

    @Test
    void searchesTextWithOnlyRequiredFieldsAndMapsTheResult() {
        server.expect(requestTo("https://places.example.test/v1/places:searchText"))
                .andExpect(header("X-Goog-Api-Key", "test-key"))
                .andExpect(header("X-Goog-FieldMask", "places.id,places.displayName,places.formattedAddress,places.location,places.primaryType"))
                .andExpect(jsonPath("$.textQuery").value("도쿄타워"))
                .andExpect(request -> System.out.println(request.getBody().toString()))
                .andExpect(jsonPath("$.locationBias.circle.radius").value(10_000))
                .andRespond(withSuccess("""
                        {"places":[{"id":"place-one","displayName":{"text":"도쿄타워"},
                          "formattedAddress":"도쿄 미나토구","primaryType":"tourist_attraction",
                          "location":{"latitude":35.6586,"longitude":139.7454}}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.searchText("도쿄타워", 35.68, 139.76)).singleElement().satisfies(place -> {
            assertThat(place.source()).isEqualTo("GOOGLE_PLACES");
            assertThat(place.externalId()).isEqualTo("place-one");
            assertThat(place.title()).isEqualTo("도쿄타워");
            assertThat(place.category()).isEqualTo("ATTRACTION");
        });
        server.verify();
    }

    @Test
    void searchesNearbyWithAllowedTypes() {
        server.expect(requestTo("https://places.example.test/v1/places:searchNearby"))
                .andExpect(jsonPath("$.includedTypes[0]").value("hospital"))
                .andExpect(jsonPath("$.maxResultCount").value(12))
                .andRespond(withSuccess("{\"places\":[]}", MediaType.APPLICATION_JSON));

        assertThat(client.searchNearby(35.68, 139.76, "MEDICAL")).isEmpty();
        server.verify();
    }

    @Test
    void skipsGoogleWhenKeyIsMissingOrCategoryIsUnknown() {
        var missingKey = new GooglePlacesClient(builder.build(), "");
        assertThat(missingKey.searchText("도쿄", null, null)).isEmpty();
        assertThat(client.searchNearby(35.68, 139.76, "UNKNOWN")).isEmpty();
        server.verify();
    }
}
