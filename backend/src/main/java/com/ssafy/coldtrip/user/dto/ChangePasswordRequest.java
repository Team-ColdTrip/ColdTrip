package com.ssafy.coldtrip.user.dto;

public record ChangePasswordRequest(String currentPassword, String newPassword) {
    @Override
    public String toString() {
        return "ChangePasswordRequest[redacted]";
    }
}
