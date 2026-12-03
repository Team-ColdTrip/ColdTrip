package com.ssafy.coldtrip.global.response;

/**
 * Body for successful API responses that return data.
 * Use HTTP 200 for reads and updates, HTTP 201 for creation,
 * and an empty body for HTTP 204 responses.
 */
public record ApiResponse<T>(T data) {
}
