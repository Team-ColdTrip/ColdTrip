package com.ssafy.coldtrip.global.exception;

import java.util.List;

/**
 * Body for API errors. The HTTP status is set by the caller.
 * Clients branch on the stable error code and display the message to users.
 */
public record ErrorResponse(String code, String message, List<FieldError> fieldErrors) {

    public ErrorResponse {
        fieldErrors = fieldErrors == null ? List.of() : List.copyOf(fieldErrors);
    }

    public ErrorResponse(String code, String message) {
        this(code, message, List.of());
    }

    /** A validation error for a request field, such as {@code email}. */
    public record FieldError(String field, String message) {
    }
}
