package com.ssafy.coldtrip.place.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.ssafy.coldtrip.global.exception.ErrorResponse;
import com.ssafy.coldtrip.global.response.ApiResponse;
import com.ssafy.coldtrip.place.dto.PlaceAssessment;
import com.ssafy.coldtrip.place.dto.PlaceDetail;
import com.ssafy.coldtrip.place.dto.PlacePhoto;
import com.ssafy.coldtrip.place.dto.PlaceResolveRequest;
import com.ssafy.coldtrip.place.dto.PlaceSearchResult;
import com.ssafy.coldtrip.place.dto.PlaceWeather;
import com.ssafy.coldtrip.place.service.PlaceDetailService;
import com.ssafy.coldtrip.place.service.PlaceSearchService;
import com.ssafy.coldtrip.place.service.PlaceWeatherService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
    private final PlaceDetailService details;
    private final PlaceWeatherService weatherService;

    public PlaceController(PlaceSearchService places, PlaceDetailService details, PlaceWeatherService weatherService) {
        this.places = places;
        this.details = details;
        this.weatherService = weatherService;
    }

    @GetMapping
    public ApiResponse<List<PlaceSearchResult>> local(@RequestParam(required = false) String city,
            @RequestParam(required = false) Integer contentType, @RequestParam(required = false) String q) {
        return new ApiResponse<>(places.local(city, contentType, q));
    }

    @GetMapping("/autocomplete")
    public ApiResponse<List<PlaceSearchResult>> worldwide(@RequestParam String q,
            @RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng) {
        return new ApiResponse<>(places.worldwide(q, lat, lng));
    }

    @GetMapping("/nearby")
    public ApiResponse<List<PlaceSearchResult>> nearby(@RequestParam double lat, @RequestParam double lng,
            @RequestParam(defaultValue = "ATTRACTION") String category) {
        return new ApiResponse<>(places.nearby(lat, lng, category));
    }

    @GetMapping("/photos")
    public ApiResponse<Map<String, PlacePhoto>> photos(@RequestParam List<String> placeIds) {
        return new ApiResponse<>(places.photos(placeIds));
    }

    @GetMapping("/weather")
    public ApiResponse<PlaceWeather> weather(@RequestParam String city, @RequestParam LocalDate date) {
        return new ApiResponse<>(weatherService.forecast(city, date));
    }

    @GetMapping("/{placeId}")
    public ApiResponse<PlaceDetail> detail(@PathVariable String placeId) {
        return new ApiResponse<>(details.detail(placeId));
    }

    @GetMapping("/{placeId}/assessment")
    public ApiResponse<PlaceAssessment> assessment(@PathVariable String placeId) {
        return new ApiResponse<>(details.assessment(placeId));
    }

    @PostMapping("/resolve")
    public ApiResponse<PlaceDetail> resolve(@RequestBody PlaceResolveRequest request) {
        return new ApiResponse<>(details.resolve(request));
    }
}

@RestControllerAdvice(assignableTypes = PlaceController.class)
class PlaceErrorHandler {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ErrorResponse> status(ResponseStatusException exception) {
        int status = exception.getStatusCode().value();
        String code = status == 400 ? "ERR_VALIDATION_FAILED"
                : status == 404 ? "ERR_NOT_FOUND" : "ERR_SERVICE_UNAVAILABLE";
        return ResponseEntity.status(exception.getStatusCode()).body(new ErrorResponse(code, exception.getReason()));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    ResponseEntity<ErrorResponse> invalidParameter() {
        return ResponseEntity.badRequest().body(new ErrorResponse("ERR_VALIDATION_FAILED", "검색 조건을 확인해 주세요."));
    }
}
