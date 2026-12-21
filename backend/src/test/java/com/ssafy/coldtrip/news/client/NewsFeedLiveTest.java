package com.ssafy.coldtrip.news.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

@EnabledIfEnvironmentVariable(named = "COLDTRIP_LIVE_FEED_CHECK", matches = "true")
class NewsFeedLiveTest {

    @Test
    void readsTheApprovedLiveFeed() {
        var source = new NewsFeedSourceCatalog().all().get(0);
        var items = new NewsFeedClient().fetch(source);

        System.out.println("approved-live-feed-items=" + items.size());
        assertThat(items).isNotEmpty();
        assertThat(items).allMatch(item -> item.url().startsWith("https://www.gov.uk/"));
        assertThat(items).allMatch(item -> item.publishedAt() != null);
    }
}
