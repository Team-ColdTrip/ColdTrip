package com.ssafy.coldtrip.user.oauth;

import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.UnknownContentTypeException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;

@Component
@EnableConfigurationProperties(SocialLoginProperties.class)
public class SocialLoginClient {

    private static final Logger LOG = LoggerFactory.getLogger(SocialLoginClient.class);

    private final SocialLoginProperties properties;
    private final RestClient client;

    @Autowired
    public SocialLoginClient(SocialLoginProperties properties) {
        this(properties, createRestClient());
    }

    SocialLoginClient(SocialLoginProperties properties, RestClient client) {
        this.properties = properties;
        this.client = client;
    }

    private static RestClient createRestClient() {
        var httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(8));
        return RestClient.builder().requestFactory(factory).build();
    }

    public boolean enabled(SocialProvider provider) {
        var credentials = properties.credentials(provider);
        return credentials != null && StringUtils.hasText(credentials.clientId())
                && (provider == SocialProvider.KAKAO || StringUtils.hasText(credentials.clientSecret()));
    }

    public URI authorizationUri(SocialProvider provider, String state, String verifier) {
        var params = new HashMap<String, String>();
        params.put("clientId", properties.credentials(provider).clientId());
        params.put("redirectUri", properties.callbackUri(provider).toString());
        params.put("state", state);

        var uri = UriComponentsBuilder.fromUriString(provider.authorizeUrl())
                .queryParam("response_type", "code")
                .queryParam("client_id", "{clientId}")
                .queryParam("redirect_uri", "{redirectUri}")
                .queryParam("state", "{state}");

        if (provider == SocialProvider.GOOGLE) {
            params.put("scope", "openid profile");
            params.put("challenge", challenge(verifier));
            uri.queryParam("scope", "{scope}")
                    .queryParam("code_challenge", "{challenge}")
                    .queryParam("code_challenge_method", "S256");
        }

        return uri.encode().buildAndExpand(params).toUri();
    }

    public SocialProfile login(SocialProvider provider, String code, String state, String verifier) {
        var credentials = properties.credentials(provider);
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", credentials.clientId());
        if (StringUtils.hasText(credentials.clientSecret())) {
            form.add("client_secret", credentials.clientSecret());
        }
        form.add("code", code);

        if (provider == SocialProvider.NAVER) {
            form.add("state", state);
        } else {
            form.add("redirect_uri", properties.callbackUri(provider).toString());
        }
        if (provider == SocialProvider.GOOGLE) {
            form.add("code_verifier", verifier);
        }

        JsonNode token;
        try {
            token = client.post().uri(provider.tokenUrl())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(form)
                    .retrieve().body(JsonNode.class);
        } catch (RestClientException exception) {
            logFailure(provider, "token request", exception);
            throw exception;
        }
        String accessToken = token == null ? "" : token.path("access_token").asString("");
        if (!StringUtils.hasText(accessToken)) {
            String error = token == null ? "" : token.path("error").asString("");
            String reason = switch (error) {
                case "invalid_client", "unauthorized_client", "invalid_grant", "invalid_request",
                        "unsupported_grant_type", "server_error", "temporarily_unavailable" -> error;
                default -> "missing_access_token";
            };
            LOG.warn("OAuth provider rejected token exchange: provider={}, reason={}", provider, reason);
            throw new RestClientException("Social provider did not return an access token");
        }

        try {
            JsonNode profile = client.get().uri(provider.profileUrl())
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve().body(JsonNode.class);
            return parseProfile(provider, profile);
        } catch (RestClientException exception) {
            logFailure(provider, "profile request", exception);
            throw exception;
        }
    }

    private static void logFailure(SocialProvider provider, String step, RestClientException exception) {
        if (exception instanceof RestClientResponseException rejected) {
            LOG.warn("OAuth {} failed: provider={}, status={}", step, provider, rejected.getStatusCode().value());
        } else if (exception instanceof UnknownContentTypeException unsupported) {
            var mediaType = unsupported.getContentType();
            LOG.warn("OAuth {} failed: provider={}, mediaType={}/{}", step, provider,
                    mediaType.getType(), mediaType.getSubtype());
        } else {
            LOG.warn("OAuth {} failed: provider={}, error={}", step, provider, exception.getClass().getSimpleName());
        }
    }

    static SocialProfile parseProfile(SocialProvider provider, JsonNode profile) {
        if (profile == null || !profile.isObject()) {
            throw new RestClientException("Social provider did not return a profile");
        }

        JsonNode subject;
        JsonNode displayName;
        switch (provider) {
            case GOOGLE -> {
                subject = profile.path("sub");
                displayName = profile.path("name");
            }
            case KAKAO -> {
                subject = profile.path("id");
                displayName = profile.path("kakao_account").path("profile").path("nickname");
                if (!subject.isIntegralNumber()) {
                    throw new RestClientException("Kakao did not return a numeric account identifier");
                }
            }
            case NAVER -> {
                if (!"00".equals(profile.path("resultcode").asString(""))) {
                    throw new RestClientException("Naver did not return a successful profile response");
                }
                subject = profile.path("response").path("id");
                displayName = profile.path("response").path("name");
            }
            default -> throw new IllegalArgumentException("Unknown social provider");
        }

        String id = subject.asString("");
        if (id.isBlank() || id.length() > 255 || (provider != SocialProvider.KAKAO && !subject.isString())) {
            throw new RestClientException("Social provider did not return a valid account identifier");
        }

        String name = displayName.isString() ? displayName.asString().strip() : "";
        if (name.isBlank()) {
            name = "여행자";
        } else if (name.length() > 50) {
            int end = Character.isHighSurrogate(name.charAt(49)) ? 49 : 50;
            name = name.substring(0, end);
        }
        return new SocialProfile(id, name);
    }

    private static String challenge(String verifier) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record SocialProfile(String subject, String name) {
    }
}
