package com.ssafy.coldtrip.user.domain;

import java.time.LocalDateTime;

public class User {

    private Long id;
    private long authVersion;
    private String email;
    private String name;
    private String passwordHash;
    private String provider;
    private String providerSubject;
    private String role = "MEMBER";
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public User() {
    }

    public User(String email, String name, String passwordHash) {
        this.email = email;
        this.name = name;
        this.passwordHash = passwordHash;
        this.provider = "email";
    }

    public static User social(String provider, String subject, String name) {
        User user = new User();
        user.name = name;
        user.provider = provider;
        user.providerSubject = subject;
        return user;
    }

    public Long getId() {
        return id;
    }

    public long getAuthVersion() {
        return authVersion;
    }

    public String getEmail() {
        return email;
    }

    public String getName() {
        return name;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getProvider() {
        return provider;
    }

    public String getRole() {
        return role == null ? "MEMBER" : role;
    }
}
