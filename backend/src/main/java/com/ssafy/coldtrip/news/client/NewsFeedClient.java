package com.ssafy.coldtrip.news.client;

import java.io.StringReader;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.xml.sax.InputSource;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** 허용 출처의 RSS/Atom을 읽고 제목·원문 URL·발행 시각만 검증해 반환한다. */
@Component
public class NewsFeedClient {
    private final RestClient restClient;

    public NewsFeedClient() {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5_000);
        requestFactory.setReadTimeout(8_000);
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    NewsFeedClient(RestClient restClient) {
        this.restClient = restClient;
    }

    public List<NewsFeedItem> fetch(NewsFeedSource source) {
        String feed = restClient.get().uri(source.url()).retrieve().body(String.class);
        if (feed == null || feed.isBlank()) {
            throw new IllegalStateException("뉴스 피드 응답이 비어 있습니다.");
        }
        return parse(source, feed);
    }

    List<NewsFeedItem> parse(NewsFeedSource source, String xml) {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            var document = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            NodeList entries = document.getElementsByTagNameNS("*", "entry");
            if (entries.getLength() == 0) {
                entries = document.getElementsByTagNameNS("*", "item");
            }

            List<NewsFeedItem> items = new ArrayList<>();
            for (int i = 0; i < entries.getLength(); i++) {
                NewsFeedItem item = parseItem(source, (Element) entries.item(i));
                if (item != null) {
                    items.add(item);
                }
            }
            return List.copyOf(items);
        } catch (Exception exception) {
            throw new IllegalStateException("뉴스 피드를 해석할 수 없습니다.", exception);
        }
    }

    private static NewsFeedItem parseItem(NewsFeedSource source, Element entry) {
        String title = text(entry, "title");
        String url = link(entry);
        LocalDateTime publishedAt = publishedAt(entry);
        if (title == null || title.isBlank() || title.length() > 255
                || !allowedUrl(source, url) || publishedAt == null) {
            return null;
        }
        String city = titleCity(source, title);
        return new NewsFeedItem(city, title, url, source.name(), publishedAt);
    }

    private static String link(Element entry) {
        NodeList links = entry.getElementsByTagNameNS("*", "link");
        for (int i = 0; i < links.getLength(); i++) {
            var link = (Element) links.item(i);
            String rel = link.getAttribute("rel");
            String href = link.getAttribute("href");
            if (href == null || href.isBlank()) {
                href = link.getTextContent();
            }
            if ((rel == null || rel.isBlank() || "alternate".equals(rel)) && href != null) {
                return href.strip();
            }
        }
        return null;
    }

    private static LocalDateTime publishedAt(Element entry) {
        for (String name : List.of("updated", "published", "pubDate")) {
            LocalDateTime parsed = parseDate(text(entry, name));
            if (parsed != null) {
                return parsed;
            }
        }
        return null;
    }

    private static LocalDateTime parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value.strip()).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            // RSS pubDate는 다음 형식으로 다시 확인한다.
        }
        try {
            return ZonedDateTime.parse(value.strip(), DateTimeFormatter.RFC_1123_DATE_TIME)
                    .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.ofInstant(Instant.parse(value.strip()), ZoneOffset.UTC);
            } catch (DateTimeParseException invalid) {
                return null;
            }
        }
    }

    private static boolean allowedUrl(NewsFeedSource source, String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(value);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getUserInfo() == null
                    && source.allowedHost().equalsIgnoreCase(uri.getHost());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static String titleCity(NewsFeedSource source, String title) {
        return source.titleCityCodes().getOrDefault(title.strip(), source.defaultCityCode());
    }

    private static String text(Element entry, String localName) {
        NodeList nodes = entry.getElementsByTagNameNS("*", localName);
        if (nodes.getLength() == 0) {
            return null;
        }
        return nodes.item(0).getTextContent().strip();
    }
}
