package com.ssafy.coldtrip.community.controller;

import com.ssafy.coldtrip.community.dto.HotplaceDto;
import com.ssafy.coldtrip.community.service.HotplaceService;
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
@RequestMapping("/api/v1/hotplaces")
public class HotplaceController {
    private final HotplaceService service;

    public HotplaceController(HotplaceService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<HotplaceDto.Hotplace>> list(@RequestParam(required = false) String city,
            @RequestParam(required = false) String category) {
        return new ApiResponse<>(service.list(city, category));
    }

    @GetMapping("/{id}")
    public ApiResponse<HotplaceDto.Hotplace> find(@PathVariable long id) {
        return new ApiResponse<>(service.find(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<HotplaceDto.Hotplace> create(Principal user, @RequestBody HotplaceDto.Input body) {
        return new ApiResponse<>(service.create(user, body));
    }

    @PatchMapping("/{id}")
    public ApiResponse<HotplaceDto.Hotplace> update(Principal user, @PathVariable long id,
                                                    @RequestBody HotplaceDto.Input body) {
        return new ApiResponse<>(service.update(user, id, body));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal user, @PathVariable long id) {
        service.delete(user, id);
    }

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
    ErrorResponse invalid() {
        return new ErrorResponse("ERR_VALIDATION_FAILED", "핫플레이스 요청을 확인해 주세요.");
    }
}
