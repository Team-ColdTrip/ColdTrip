package com.ssafy.coldtrip.place.adapter;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.ssafy.coldtrip.place.adapter.GeoapifyPlaceClient.PlaceDetails;
import com.ssafy.coldtrip.place.dto.PlacePhoto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.MissingNode;

@Component
public class PlacePhotoClient {
    private static final Pattern ARTICLE = Pattern.compile("([a-z][a-z-]{1,11}):(.+)");
    private static final Pattern TITLE = Pattern.compile("[^#<>\\[\\]{}|\\p{Cntrl}]{1,240}");
    private static final Pattern HTML_TAG = Pattern.compile("<[^>]+>");
    private static final Pattern PHOTO_FILE = Pattern.compile("(?i)\\.(?:jpe?g|png|webp|tiff?)$");
    private static final String PAGE_IMAGE_PROPS = "thumbnail|name";
    private static final String PAGE_IMAGES = "https://{wiki}.wikipedia.org/w/api.php"
            + "?action=query&format=json&formatversion=2&redirects=1&prop=pageimages&piprop={props}"
            + "&pithumbsize=320&titles={titles}";
    private static final String SEARCH_PAGE_IMAGE = "https://{wiki}.wikipedia.org/w/api.php"
            + "?action=query&format=json&formatversion=2&redirects=1&generator=search&gsrsearch={query}"
            + "&gsrlimit=5&prop=pageimages&piprop={props}&pithumbsize=320";
    private static final String COMMONS = "https://commons.wikimedia.org/w/api.php"
            + "?action=query&format=json&formatversion=2&redirects=1&prop=imageinfo&titles={titles}"
            + "&iiprop={properties}&iilimit=1&iiextmetadatafilter={metadata}";
    private static final Set<String> THUMBNAIL_HOSTS = Set.of("thumb.wikimedia.org", "upload.wikimedia.org");
    private static final List<String> SEARCH_WIKIS = List.of("ko", "en");

    private final RestClient http;

    @Autowired
    public PlacePhotoClient() {
        this(client());
    }

    PlacePhotoClient(RestClient http) {
        this.http = http;
    }

    private static RestClient client() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(1500)).build());
        factory.setReadTimeout(Duration.ofSeconds(2));
        return RestClient.builder().requestFactory(factory)
                .defaultHeader(HttpHeaders.USER_AGENT, "ColdTrip/0.1 (https://github.com/Team-ColdTrip/ColdTrip)")
                .build();
    }

    public Map<String, PlacePhoto> find(Map<String, PlaceDetails> places) {
        Map<String, WikiPage> pages = taggedPages(places);
        places.forEach((id, details) -> {
            if (pages.containsKey(id) || details.name().isBlank() || article(details.wikipedia()) != null) return;
            for (String wiki : SEARCH_WIKIS) {
                WikiPage page = search(wiki, details.name());
                if (page != null) {
                    pages.put(id, page);
                    return;
                }
            }
        });
        if (pages.isEmpty()) return Map.of();

        Set<String> files = new LinkedHashSet<>();
        pages.values().forEach(page -> files.add(page.file()));
        Map<String, Credit> credits = commonsCredits(files);
        Map<String, PlacePhoto> photos = new HashMap<>();
        pages.forEach((id, page) -> photos.put(id, photo(page, credits.get(page.file()))));
        return photos;
    }

    private Map<String, WikiPage> taggedPages(Map<String, PlaceDetails> places) {
        Map<String, Article> articles = new LinkedHashMap<>();
        Map<String, Set<String>> titlesByWiki = new LinkedHashMap<>();
        places.forEach((id, details) -> {
            Article article = article(details.wikipedia());
            if (article == null) return;
            articles.put(id, article);
            titlesByWiki.computeIfAbsent(article.wiki(), wiki -> new LinkedHashSet<>()).add(article.title());
        });

        Map<String, WikiPage> pages = new HashMap<>();
        titlesByWiki.forEach((wiki, titles) -> {
            Map<String, JsonNode> found = pageImages(wiki, titles);
            articles.forEach((id, article) -> {
                if (!wiki.equals(article.wiki())) return;
                WikiPage page = wikiPage(wiki, found.get(article.title()));
                if (page != null) pages.put(id, page);
            });
        });
        return pages;
    }

    private Map<String, JsonNode> pageImages(String wiki, Set<String> titles) {
        JsonNode query = get(PAGE_IMAGES, wiki, PAGE_IMAGE_PROPS, String.join("|", titles)).path("query");
        Map<String, String> aliases = aliases(query);
        Map<String, JsonNode> pages = new HashMap<>();
        for (JsonNode page : query.path("pages")) {
            pages.put(page.path("title").asString(""), page);
        }
        Map<String, JsonNode> found = new HashMap<>();
        for (String title : titles) {
            JsonNode page = pages.get(resolveTitle(title, aliases));
            if (page != null) found.put(title, page);
        }
        return found;
    }

    private WikiPage search(String wiki, String name) {
        JsonNode query = get(SEARCH_PAGE_IMAGE, wiki, name, PAGE_IMAGE_PROPS).path("query");
        String expectedTitle = normalizeTitle(name);
        if (expectedTitle.isEmpty()) return null;
        for (JsonNode page : query.path("pages")) {
            if (!expectedTitle.equals(normalizeTitle(page.path("title").asString("")))) continue;
            WikiPage pageImage = wikiPage(wiki, page);
            if (pageImage != null) return pageImage;
        }
        return null;
    }

    private static String normalizeTitle(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .replace('_', ' ')
                .strip()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    private Map<String, Credit> commonsCredits(Set<String> files) {
        if (files.isEmpty()) return Map.of();
        Set<String> titles = new LinkedHashSet<>();
        files.forEach(file -> titles.add("File:" + file));
        JsonNode query = get(COMMONS, String.join("|", titles), "url|extmetadata",
                "Artist|LicenseShortName|LicenseUrl").path("query");
        Map<String, String> aliases = aliases(query);
        Map<String, JsonNode> pages = new HashMap<>();
        for (JsonNode page : query.path("pages")) {
            pages.put(page.path("title").asString(""), page);
        }
        Map<String, Credit> credits = new HashMap<>();
        for (String file : files) {
            JsonNode page = pages.get(resolveTitle("File:" + file, aliases));
            if (page == null) continue;
            JsonNode info = page.path("imageinfo").path(0);
            JsonNode metadata = info.path("extmetadata");
            String filePage = info.path("descriptionurl").asString("");
            String artist = metadataText(metadata, "Artist");
            String license = metadataText(metadata, "LicenseShortName");
            String licenseUrl = metadataText(metadata, "LicenseUrl");
            credits.put(file, new Credit(
                    isWikimediaUrl(filePage, Set.of("commons.wikimedia.org")) ? filePage : null,
                    artist.isBlank() ? null : artist, license.isBlank() ? null : license,
                    isWikimediaUrl(licenseUrl, Set.of("creativecommons.org", "www.creativecommons.org"))
                            ? licenseUrl : null));
        }
        return credits;
    }

    private static PlacePhoto photo(WikiPage page, Credit credit) {
        return new PlacePhoto(page.thumbnail(), "WIKIPEDIA",
                credit != null && credit.filePage() != null ? credit.filePage() : articleUrl(page),
                credit == null ? null : credit.artist(), credit == null ? null : credit.license(),
                credit == null ? null : credit.licenseUrl());
    }

    private static String articleUrl(WikiPage page) {
        String title = URLEncoder.encode(page.title().replace(' ', '_'), StandardCharsets.UTF_8).replace("+", "%20");
        return "https://" + page.wiki() + ".wikipedia.org/wiki/" + title;
    }

    private static WikiPage wikiPage(String wiki, JsonNode page) {
        if (page == null) return null;
        String title = page.path("title").asString("");
        String file = page.path("pageimage").asString("");
        String thumbnail = page.path("thumbnail").path("source").asString("");
        if (title.isBlank() || file.isBlank() || !PHOTO_FILE.matcher(file.strip()).find()
                || !isWikimediaUrl(thumbnail, THUMBNAIL_HOSTS)) return null;
        return new WikiPage(wiki, title, file, thumbnail);
    }

    private static Article article(String wikipedia) {
        String value = wikipedia.strip();
        if (value.isEmpty()) return null;
        Matcher matcher = ARTICLE.matcher(value);
        if (matcher.matches()) return article(matcher.group(1).toLowerCase(Locale.ROOT), matcher.group(2).strip());
        return article("en", value);
    }

    private static Article article(String wiki, String title) {
        return TITLE.matcher(title).matches() ? new Article(wiki, title) : null;
    }

    private static Map<String, String> aliases(JsonNode query) {
        Map<String, String> aliases = new HashMap<>();
        for (String kind : Set.of("normalized", "redirects")) {
            for (JsonNode alias : query.path(kind)) {
                aliases.put(alias.path("from").asString(""), alias.path("to").asString(""));
            }
        }
        return aliases;
    }

    private static String resolveTitle(String title, Map<String, String> aliases) {
        Set<String> visited = new HashSet<>();
        while (aliases.containsKey(title) && visited.add(title)) {
            title = aliases.get(title);
        }
        return title;
    }

    private static String metadataText(JsonNode metadata, String key) {
        String value = metadata.path(key).path("value").asString("");
        return HtmlUtils.htmlUnescape(HTML_TAG.matcher(value).replaceAll("")).strip();
    }

    private static boolean isWikimediaUrl(String value, Set<String> hosts) {
        try {
            URI uri = URI.create(value);
            return "https".equalsIgnoreCase(uri.getScheme()) && hosts.stream().anyMatch(host -> host.equalsIgnoreCase(uri.getHost()))
                    && uri.getUserInfo() == null;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private JsonNode get(String uri, Object... variables) {
        try {
            JsonNode result = http.get().uri(uri, variables).retrieve().body(JsonNode.class);
            return result == null ? MissingNode.getInstance() : result;
        } catch (RestClientException exception) {
            return MissingNode.getInstance();
        }
    }

    private record Article(String wiki, String title) {
    }

    private record WikiPage(String wiki, String title, String file, String thumbnail) {
    }

    private record Credit(String filePage, String artist, String license, String licenseUrl) {
    }
}
