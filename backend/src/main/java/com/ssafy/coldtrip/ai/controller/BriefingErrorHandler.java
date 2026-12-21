package com.ssafy.coldtrip.ai.controller;

import com.ssafy.coldtrip.ai.service.RouteCoachService;
import com.ssafy.coldtrip.global.exception.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = BriefingController.class)
class BriefingErrorHandler {

    @ExceptionHandler(RouteCoachService.Failure.class)
    ResponseEntity<ErrorResponse> failure(RouteCoachService.Failure failure) {
        return ResponseEntity.status(failure.status())
                .body(new ErrorResponse(failure.code(), failure.getMessage()));
    }

    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class})
    ResponseEntity<ErrorResponse> invalid() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("ERR_VALIDATION_FAILED", "브리핑 요청값을 확인해 주세요."));
    }
}
