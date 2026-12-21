package com.ssafy.coldtrip.user.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class UserInputException extends ResponseStatusException {

    private final String field;

    public UserInputException(HttpStatus status, String field, String message) {
        super(status, message);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
