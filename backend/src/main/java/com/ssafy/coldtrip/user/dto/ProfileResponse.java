package com.ssafy.coldtrip.user.dto;

import com.ssafy.coldtrip.user.domain.User;

public record ProfileResponse(Long id, String email, String name, String role) {

    public static ProfileResponse from(User user) {
        return new ProfileResponse(user.getId(), user.getEmail(), user.getName(), user.getRole());
    }
}
