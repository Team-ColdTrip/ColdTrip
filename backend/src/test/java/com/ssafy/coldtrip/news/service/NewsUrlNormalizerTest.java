package com.ssafy.coldtrip.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class NewsUrlNormalizerTest {
    private final NewsUrlNormalizer normalizer = new NewsUrlNormalizer();

    @Test
    void removesFragmentAndTrackingButKeepsIdentityQuery() {
        String first = normalizer.normalize(
                "https://www.gov.uk/foreign-travel-advice/france?utm_source=x&id=42&fbclid=y&lang=ko#detail");
        String second = normalizer.normalize(
                "https://www.gov.uk/foreign-travel-advice/france?id=42&lang=ko&gclid=z#other");

        assertThat(first).isEqualTo("https://www.gov.uk/foreign-travel-advice/france?id=42&lang=ko");
        assertThat(second).isEqualTo(first);
    }

    @Test
    void rejectsNonHttpsAndCredentials() {
        assertThrows(IllegalArgumentException.class,
                () -> normalizer.normalize("http://www.gov.uk/news"));
        assertThrows(IllegalArgumentException.class,
                () -> normalizer.normalize("https://user:pass@www.gov.uk/news"));
    }
}
