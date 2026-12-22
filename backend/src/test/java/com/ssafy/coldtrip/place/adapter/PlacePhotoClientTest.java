package com.ssafy.coldtrip.place.adapter;

import java.net.SocketTimeoutException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.ssafy.coldtrip.place.adapter.GeoapifyPlaceClient.PlaceDetails;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PlacePhotoClientTest {
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final PlacePhotoClient client = new PlacePhotoClient(builder.build());

    @Test
    void usesTheWikipediaArticlePageImageAndCreditsTheCommonsFile() {
        server.expect(requestTo(startsWith("https://en.wikipedia.org/w/api.php?")))
                .andExpect(queryParam("piprop", "thumbnail%7Cname"))
                .andExpect(queryParam("titles", "Tokyo%20Tower"))
                .andRespond(withSuccess("""
                        {"query":{"normalized":[{"from":"Tokyo Tower","to":"Tokyo tower"}],
                        "redirects":[{"from":"Tokyo tower","to":"Tokyo Tower (building)"}],"pages":[
                          {"title":"Tokyo Tower (building)","pageimage":"Tokyo Tower.jpg",
                           "thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/tower.jpg"}}
                        ]}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith("https://commons.wikimedia.org/w/api.php?")))
                .andExpect(queryParam("titles", containsString("Tokyo%20Tower.jpg")))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"title":"File:Tokyo Tower.jpg","imageinfo":[{
                          "descriptionurl":"https://commons.wikimedia.org/wiki/File:Tokyo_Tower.jpg",
                          "extmetadata":{"Artist":{"value":"<b>A &amp; B</b>"},"LicenseShortName":{"value":"CC BY-SA 4.0"},
                            "LicenseUrl":{"value":"https://creativecommons.org/licenses/by-sa/4.0/"}}
                        }]}]}}
                        """, MediaType.APPLICATION_JSON));

        var photos = client.find(places("51ab12", new PlaceDetails("en:Tokyo Tower", "도쿄 타워")));
        assertThat(photos).containsOnlyKeys("51ab12");
        assertThat(photos.get("51ab12").url())
                .isEqualTo("https://upload.wikimedia.org/wikipedia/commons/thumb/tower.jpg");
        assertThat(photos.get("51ab12").source()).isEqualTo("WIKIPEDIA");
        assertThat(photos.get("51ab12").filePage()).endsWith("/File:Tokyo_Tower.jpg");
        assertThat(photos.get("51ab12").artist()).isEqualTo("A & B");
        assertThat(photos.get("51ab12").license()).isEqualTo("CC BY-SA 4.0");
        assertThat(photos.get("51ab12").licenseUrl()).isEqualTo("https://creativecommons.org/licenses/by-sa/4.0/");
        server.verify();
    }

    @Test
    void searchesWikipediaByNameWhenThePlaceHasNoArticleTag() {
        server.expect(requestTo(startsWith("https://ko.wikipedia.org/w/api.php?")))
                .andExpect(queryParam("piprop", "thumbnail%7Cname"))
                .andExpect(queryParam("gsrsearch", "Eiffel%20Tower"))
                .andExpect(queryParam("gsrlimit", "5"))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"title":"에펠탑","pageimage":"Tour Eiffel.jpg",
                          "thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/eiffel.jpg"}}]}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith("https://en.wikipedia.org/w/api.php?")))
                .andExpect(queryParam("gsrsearch", "Eiffel%20Tower"))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"title":"Eiffel Tower","pageimage":"Tour Eiffel.jpg",
                          "thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/eiffel.jpg"}}]}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith("https://commons.wikimedia.org/w/api.php?")))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"title":"File:Tour Eiffel.jpg","imageinfo":[{
                          "descriptionurl":"https://commons.wikimedia.org/wiki/File:Tour_Eiffel.jpg",
                          "extmetadata":{"Artist":{"value":"Photographer"},"LicenseShortName":{"value":"CC BY 2.0"}}
                        }]}]}}
                        """, MediaType.APPLICATION_JSON));

        var photos = client.find(places("51ab34", new PlaceDetails("", "Eiffel Tower")));
        assertThat(photos.get("51ab34").url()).endsWith("eiffel.jpg");
        assertThat(photos.get("51ab34").license()).isEqualTo("CC BY 2.0");
        server.verify();
    }

    @Test
    void rejectsSearchResultsWhoseTitleDoesNotMatchThePlaceName() {
        server.expect(requestTo(startsWith("https://ko.wikipedia.org/w/api.php?")))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"title":"후쿠오카 공항 경찰서 (지진)","pageimage":"Fukuoka_Earthquake_20050320_Maruzen.jpg",
                          "thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/earthquake.jpg"}}]}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith("https://en.wikipedia.org/w/api.php?")))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"title":"Fukuoka Airport","pageimage":"Kansai International Airport.jpg",
                          "thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/kansai.jpg"}}]}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.find(places("51ab90", new PlaceDetails("", "후쿠오카 공항 경찰서")))).isEmpty();
        server.verify();
    }

    @Test
    void ignoresSvgMapsEvenWhenTheWikipediaArticleMatches() {
        server.expect(requestTo(startsWith("https://en.wikipedia.org/w/api.php?")))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"title":"Tokyo Skytree East Tower","pageimage":"Map_Tokyo_special_wards.svg",
                          "thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/map.svg.png"}}]}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.find(places("51ab91", new PlaceDetails("en:Tokyo Skytree East Tower", "도쿄 스카이트리 이스트 타워")))).isEmpty();
        server.verify();
    }

    @Test
    void linksTheArticleWhenCommonsHasNoCreditForThePageImage() {
        server.expect(requestTo(startsWith("https://en.wikipedia.org/w/api.php?")))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"title":"Tokyo Tower","pageimage":"Tokyo Tower.jpg",
                          "thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/tower.jpg"}}]}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith("https://commons.wikimedia.org/w/api.php?")))
                .andRespond(withSuccess("""
                        {"query":{"pages":[{"title":"File:Tokyo Tower.jpg","missing":true}]}}
                        """, MediaType.APPLICATION_JSON));

        var photos = client.find(places("51ab12", new PlaceDetails("en:Tokyo Tower", "도쿄 타워")));
        assertThat(photos.get("51ab12").filePage()).isEqualTo("https://en.wikipedia.org/wiki/Tokyo_Tower");
        assertThat(photos.get("51ab12").artist()).isNull();
        assertThat(photos.get("51ab12").license()).isNull();
        server.verify();
    }

    @Test
    void treatsWikipediaFailureAsMissingPhotos() {
        server.expect(requestTo(startsWith("https://en.wikipedia.org/w/api.php?")))
                .andRespond(withServiceUnavailable());

        assertThat(client.find(places("51ab12", new PlaceDetails("en:Tokyo Tower", "")))).isEmpty();
        server.verify();
    }

    @Test
    void treatsWikipediaTimeoutsAsMissingPhotos() {
        server.expect(requestTo(startsWith("https://ko.wikipedia.org/w/api.php?")))
                .andRespond(withException(new SocketTimeoutException()));
        server.expect(requestTo(startsWith("https://en.wikipedia.org/w/api.php?")))
                .andRespond(withServiceUnavailable());

        assertThat(client.find(places("51ab34", new PlaceDetails("", "Eiffel Tower")))).isEmpty();
        server.verify();
    }

    private static Map<String, PlaceDetails> places(String id, PlaceDetails details) {
        Map<String, PlaceDetails> places = new LinkedHashMap<>();
        places.put(id, details);
        return places;
    }
}
