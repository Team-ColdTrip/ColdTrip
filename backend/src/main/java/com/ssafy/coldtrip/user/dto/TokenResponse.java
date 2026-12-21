package com.ssafy.coldtrip.user.dto;

import java.time.Instant;

public record TokenResponse(String accessToken, Instant expiresAt) {

    @Override
    public String toString() {
        return "TokenResponse[redacted]";
    }
}
