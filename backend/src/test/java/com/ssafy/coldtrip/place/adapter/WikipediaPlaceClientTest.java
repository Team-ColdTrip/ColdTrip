package com.ssafy.coldtrip.place.adapter;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class WikipediaPlaceClientTest {
    private final RestClient.Builder builder = RestClient.builder().baseUrl("https://ko.wikipedia.example.test");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final WikipediaPlaceClient client = new WikipediaPlaceClient(builder.build());

    @Test
    void looksUpAnEnglishPlaceTitleAndCoordinates() {
        server.expect(requestTo(startsWith("https://ko.wikipedia.example.test/w/api.php?")))
                .andExpect(queryParam("prop", "langlinks%7Ccoordinates"))
                .andExpect(queryParam("titles", "%EB%B0%A9%EC%BD%95%20%EC%99%95%EA%B6%81"))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"langlinks":[{"lang":"en","title":"Grand Palace"}],
                            "coordinates":[{"lat":13.7501,"lon":100.492,"globe":"earth"}]}]}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.findPlace("방콕 왕궁"))
                .contains(new WikipediaPlaceClient.PlaceReference("Grand Palace", "방콕 왕궁", 13.7501, 100.492));
        server.verify();
    }

    @Test
    void checksTheLinkedEnglishArticleWhenTheKoreanArticleLacksCoordinates() {
        server.expect(requestTo(startsWith("https://ko.wikipedia.example.test/w/api.php?")))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"langlinks":[{"lang":"en","title":"Tokyo Station"}]}]}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith("https://en.wikipedia.org/w/api.php?")))
                .andExpect(queryParam("titles", "Tokyo%20Station"))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"coordinates":[{"lat":35.68,"lon":139.76,"globe":"earth"}]}]}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.findPlace("도쿄역"))
                .contains(new WikipediaPlaceClient.PlaceReference("Tokyo Station", "도쿄역", 35.68, 139.76));
        server.verify();
    }

    @Test
    void skipsTheReferenceWhenWikipediaIsUnavailable() {
        server.expect(requestTo(startsWith("https://ko.wikipedia.example.test/w/api.php?")))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThat(client.findPlace("에펠탑")).isEmpty();
        server.verify();
    }
}
