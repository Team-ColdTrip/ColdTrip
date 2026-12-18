package com.ssafy.coldtrip.place.controller;

import java.util.List;

import com.ssafy.coldtrip.global.exception.ErrorResponse;
import com.ssafy.coldtrip.global.response.ApiResponse;
import com.ssafy.coldtrip.place.dto.PlaceSearchResult;
import com.ssafy.coldtrip.place.service.PlaceSearchService;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/places")
public class PlaceController {
    private final PlaceSearchService places;

    public PlaceController(PlaceSearchService places) {
        this.places = places;
    }

    @GetMapping
    public ApiResponse<List<PlaceSearchResult>> local(@RequestParam(required = false) String city,
            @RequestParam(required = false) Integer contentType, @RequestParam(required = false) String q) {
        return new ApiResponse<>(places.local(city, contentType, q));
    }

    @GetMapping("/autocomplete")
    public ApiResponse<List<PlaceSearchResult>> worldwide(@RequestParam String q) {
        return new ApiResponse<>(places.worldwide(q));
    }
}

@RestControllerAdvice(assignableTypes = PlaceController.class)
class PlaceErrorHandler {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ErrorResponse> status(ResponseStatusException exception) {
        String code = exception.getStatusCode().value() == 400
                ? "ERR_VALIDATION_FAILED" : "ERR_SERVICE_UNAVAILABLE";
        return ResponseEntity.status(exception.getStatusCode()).body(new ErrorResponse(code, exception.getReason()));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    ResponseEntity<ErrorResponse> invalidParameter() {
        return ResponseEntity.badRequest().body(new ErrorResponse("ERR_VALIDATION_FAILED", "검색 조건을 확인해 주세요."));
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<ErrorResponse> unavailable() {
        return ResponseEntity.status(503).body(new ErrorResponse("ERR_SERVICE_UNAVAILABLE", "장소 목록을 불러올 수 없어요."));
    }
}
