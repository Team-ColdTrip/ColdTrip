package com.ssafy.coldtrip.user.dto;

public record SignupRequest(String email, String name, String password) {
    @Override
    public String toString() {
        return "SignupRequest[redacted]";
    }
}
