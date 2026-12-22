package com.ssafy.coldtrip.news.client;

import com.ssafy.coldtrip.news.dto.NewsDto;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GovUkNewsContentClientTest {

    @Test
    void readsDescriptionChangeAndBodyWithoutHtml() {
        var builder = RestClient.builder().baseUrl("https://www.gov.uk");
        var server = MockRestServiceServer.bindTo(builder).build();
        var client = new GovUkNewsContentClient(builder.build());
        server.expect(requestTo("https://www.gov.uk/api/content/foreign-travel-advice/japan"))
                .andRespond(withSuccess("""
                        {"description":"FCDO travel advice for Japan",
                         "details":{"change_description":"New earthquake guidance",
                         "parts":[{"title":"Warnings and insurance","body":"<p>Follow <strong>local guidance</strong>.</p>"}]}}
                        """, MediaType.APPLICATION_JSON));
        var item = new NewsDto.Item(1, "TOKYO", "Japan", "https://www.gov.uk/foreign-travel-advice/japan",
                "GOV.UK", LocalDateTime.now(), LocalDateTime.now());

        String text = client.read(item);

        assertThat(text).contains("New earthquake guidance", "Follow local guidance.").doesNotContain("<p>");
        server.verify();
    }
}
