package com.ssafy.coldtrip.news.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class NewsFeedClientTest {
    private final NewsFeedSource source = new NewsFeedSourceCatalog().all().get(0);
    private final NewsFeedClient client = new NewsFeedClient();

    @Test
    void parsesAtomEntryAndConvertsItsTimeToUtc() {
        var items = client.parse(source, """
                <?xml version="1.0" encoding="UTF-8"?>
                <feed xmlns="http://www.w3.org/2005/Atom">
                  <entry>
                    <updated>2026-12-18T21:00:00+09:00</updated>
                    <link rel="alternate" href="https://www.gov.uk/foreign-travel-advice/france"/>
                    <title>France</title>
                  </entry>
                  <entry>
                    <updated>not-a-date</updated>
                    <link rel="alternate" href="https://www.gov.uk/foreign-travel-advice/japan"/>
                    <title>Japan</title>
                  </entry>
                  <entry>
                    <updated>2026-12-18T12:00:00Z</updated>
                    <link rel="alternate" href="https://example.com/phishing"/>
                    <title>Bad URL</title>
                  </entry>
                </feed>
                """);

        assertThat(items).hasSize(1);
        assertThat(items.get(0).cityCode()).isEqualTo("PARIS");
        assertThat(items.get(0).publishedAt()).isEqualTo(LocalDateTime.of(2026, 12, 18, 12, 0));
        assertThat(items.get(0).source()).isEqualTo("GOV.UK Foreign Travel Advice");
    }

    @Test
    void parsesRssItemAndMapsCountryToPresetCity() {
        var items = client.parse(source, """
                <rss version="2.0"><channel>
                  <item>
                    <title>Thailand</title>
                    <link>https://www.gov.uk/foreign-travel-advice/thailand?utm_source=feed</link>
                    <pubDate>Fri, 18 Dec 2026 08:00:00 GMT</pubDate>
                  </item>
                </channel></rss>
                """);

        assertThat(items).hasSize(1);
        assertThat(items.get(0).cityCode()).isEqualTo("BANGKOK");
        assertThat(items.get(0).title()).isEqualTo("Thailand");
        assertThat(items.get(0).url()).contains("utm_source=feed");
        assertThat(items.get(0).publishedAt()).isEqualTo(LocalDateTime.of(2026, 12, 18, 8, 0));
    }

    @Test
    void rejectsDoctypeDeclarations() {
        String xml = """
                <!DOCTYPE feed [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                <feed xmlns="http://www.w3.org/2005/Atom"><title>&xxe;</title></feed>
                """;

        assertThrows(IllegalStateException.class, () -> client.parse(source, xml));
    }
}
