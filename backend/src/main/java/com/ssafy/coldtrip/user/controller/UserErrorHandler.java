package com.ssafy.coldtrip.user.controller;

import java.util.List;

import com.ssafy.coldtrip.global.exception.ErrorResponse;
import com.ssafy.coldtrip.user.service.UserInputException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = {UserController.class, SocialLoginController.class})
public class UserErrorHandler {

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> invalidBody() {
        return ResponseEntity.badRequest().body(new ErrorResponse("ERR_VALIDATION_FAILED", "요청 내용을 확인해 주세요."));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> status(ResponseStatusException exception) {
        var status = HttpStatus.valueOf(exception.getStatusCode().value());
        String code = switch (status) {
            case BAD_REQUEST -> "ERR_VALIDATION_FAILED";
            case CONFLICT -> "ERR_EMAIL_ALREADY_EXISTS";
            default -> "ERR_" + status.name();
        };
        var fields = exception instanceof UserInputException input
                ? List.of(new ErrorResponse.FieldError(input.field(), input.getReason()))
                : List.<ErrorResponse.FieldError>of();
        return ResponseEntity.status(status).body(new ErrorResponse(code, exception.getReason(), fields));
    }
}
