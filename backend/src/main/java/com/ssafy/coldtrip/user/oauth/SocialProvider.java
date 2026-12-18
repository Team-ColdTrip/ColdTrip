package com.ssafy.coldtrip.user.oauth;

import java.util.Arrays;

public enum SocialProvider {
    GOOGLE("google", "https://accounts.google.com/o/oauth2/v2/auth", "https://oauth2.googleapis.com/token",
            "https://openidconnect.googleapis.com/v1/userinfo"),
    KAKAO("kakao", "https://kauth.kakao.com/oauth/authorize", "https://kauth.kakao.com/oauth/token",
            "https://kapi.kakao.com/v2/user/me"),
    NAVER("naver", "https://nid.naver.com/oauth2.0/authorize", "https://nid.naver.com/oauth2.0/token",
            "https://openapi.naver.com/v1/nid/me");

    private final String key;
    private final String authorizeUrl;
    private final String tokenUrl;
    private final String profileUrl;

    SocialProvider(String key, String authorizeUrl, String tokenUrl, String profileUrl) {
        this.key = key;
        this.authorizeUrl = authorizeUrl;
        this.tokenUrl = tokenUrl;
        this.profileUrl = profileUrl;
    }

    public String key() {
        return key;
    }

    String authorizeUrl() {
        return authorizeUrl;
    }

    String tokenUrl() {
        return tokenUrl;
    }

    String profileUrl() {
        return profileUrl;
    }

    public static SocialProvider fromKey(String key) {
        return Arrays.stream(values()).filter(provider -> provider.key.equals(key)).findFirst().orElse(null);
    }
}
