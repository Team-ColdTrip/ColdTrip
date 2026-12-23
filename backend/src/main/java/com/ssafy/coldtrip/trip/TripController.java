package com.ssafy.coldtrip.trip;

import com.ssafy.coldtrip.global.exception.ErrorResponse;
import com.ssafy.coldtrip.global.response.ApiResponse;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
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

@RestController
@RequestMapping("/api/v1/my-trips")
public class TripController {
    private final TripService service;

    public TripController(TripService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TripDto.Detail> save(Principal user, @RequestBody TripDto.Create body) {
        return new ApiResponse<>(service.save(service.owner(user), body));
    }

    @GetMapping
    public ApiResponse<List<TripDto.Summary>> list(Principal user) {
        return new ApiResponse<>(service.list(service.owner(user)));
    }

    @GetMapping("/{id}")
    public ApiResponse<TripDto.Detail> get(Principal user, @PathVariable long id) {
        return new ApiResponse<>(service.get(service.owner(user), id));
    }

    @PatchMapping("/{id}")
    public ApiResponse<TripDto.Detail> update(Principal user, @PathVariable long id,
                                              @RequestBody TripDto.Update body) {
        return new ApiResponse<>(service.update(service.owner(user), id, body));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal user, @PathVariable long id, @RequestParam int version) {
        service.delete(service.owner(user), id, version);
    }

    @ExceptionHandler(TripService.Failure.class)
    ResponseEntity<ErrorResponse> failure(TripService.Failure failure) {
        return ResponseEntity.status(failure.status)
                .body(new ErrorResponse(failure.code, failure.getMessage()));
    }

    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErrorResponse invalid() {
        return new ErrorResponse("ERR_VALIDATION_FAILED", "제목, 일정 입력값과 버전을 확인하세요.");
    }
}
