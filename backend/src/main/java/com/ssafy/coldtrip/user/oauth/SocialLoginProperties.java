package com.ssafy.coldtrip.user.oauth;

import java.net.URI;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("coldtrip.oauth")
public record SocialLoginProperties(URI publicOrigin, Credentials google, Credentials kakao, Credentials naver) {

    public SocialLoginProperties {
        if (publicOrigin == null || publicOrigin.getHost() == null || publicOrigin.getRawUserInfo() != null
                || publicOrigin.getRawQuery() != null || publicOrigin.getRawFragment() != null
                || !(publicOrigin.getPath().isEmpty() || "/".equals(publicOrigin.getPath()))
                || !("http".equals(publicOrigin.getScheme()) || "https".equals(publicOrigin.getScheme()))) {
            throw new IllegalArgumentException("coldtrip.oauth.public-origin must be an HTTP(S) origin");
        }
    }

    Credentials credentials(SocialProvider provider) {
        return switch (provider) {
            case GOOGLE -> google;
            case KAKAO -> kakao;
            case NAVER -> naver;
        };
    }

    URI callbackUri(SocialProvider provider) {
        return publicOrigin.resolve("/api/auth/social/" + provider.key() + "/callback");
    }

    public record Credentials(String clientId, String clientSecret) {
        @Override
        public String toString() {
            return "Credentials[redacted]";
        }
    }
}
