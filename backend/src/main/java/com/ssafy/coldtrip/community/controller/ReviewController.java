package com.ssafy.coldtrip.community.controller;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import com.ssafy.coldtrip.community.service.ReviewService;
import com.ssafy.coldtrip.global.exception.ErrorResponse;
import com.ssafy.coldtrip.global.response.ApiResponse;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/place-reviews")
public class ReviewController {
    private final ReviewService service;
    public ReviewController(ReviewService service) { this.service = service; }

    @GetMapping(params = "!page")
    public ApiResponse<List<ReviewDto.Review>> list(@RequestParam String placeId) {
        return new ApiResponse<>(service.list(placeId));
    }

    @GetMapping(params = "page")
    public ApiResponse<ReviewDto.Page> page(@RequestParam String placeId, @RequestParam int page) {
        return new ApiResponse<>(service.page(placeId, page));
    }

    @GetMapping("/summary")
    public ApiResponse<List<ReviewDto.Summary>> summaries() {
        return new ApiResponse<>(service.summaries());
    }

    @GetMapping("/places")
    public ApiResponse<List<ReviewDto.PlaceSummary>> places() {
        return new ApiResponse<>(service.places());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ReviewDto.Review> create(Principal user, @RequestBody ReviewDto.Create body) {
        return new ApiResponse<>(service.create(user, body));
    }

    @PatchMapping("/{id}")
    public ApiResponse<ReviewDto.Review> update(Principal user, @PathVariable long id,
                                              @RequestBody ReviewDto.Update body) {
        return new ApiResponse<>(service.update(user, id, body));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal user, @PathVariable long id) { service.delete(user, id); }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ErrorResponse> failure(ResponseStatusException failure) {
        String code = switch (failure.getStatusCode().value()) {
            case 401 -> "ERR_UNAUTHORIZED";
            case 403 -> "ERR_FORBIDDEN";
            case 404 -> "ERR_NOT_FOUND";
            default -> "ERR_VALIDATION_FAILED";
        };
        return ResponseEntity.status(failure.getStatusCode()).body(new ErrorResponse(code, failure.getReason()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErrorResponse invalid() { return new ErrorResponse("ERR_VALIDATION_FAILED", "후기 요청을 확인해 주세요."); }
}
