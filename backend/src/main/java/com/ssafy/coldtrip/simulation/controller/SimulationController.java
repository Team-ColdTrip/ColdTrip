package com.ssafy.coldtrip.simulation.controller;

import com.ssafy.coldtrip.global.exception.ErrorResponse;
import com.ssafy.coldtrip.global.response.ApiResponse;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import com.ssafy.coldtrip.simulation.service.SimulateTrip;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SimulationController {
    private final SimulateTrip service;

    public SimulationController(SimulateTrip service) {
        this.service = service;
    }

    /** 입력한 동선을 계산해 반환한다. 여행 저장은 별도 요청으로 처리한다. */
    @PostMapping("/api/v1/simulations")
    public ApiResponse<SimulationResponse> simulate(@RequestBody SimulationRequest request) {
        return new ApiResponse<>(service.simulate(request));
    }

    /** 잘못된 JSON이나 유효하지 않은 여정에는 공통 오류 형식으로 응답한다. */
    @ExceptionHandler({HttpMessageNotReadableException.class, IllegalArgumentException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse invalidRequest() {
        return new ErrorResponse("ERR_VALIDATION_FAILED", "도시, 이동 경로, 항공편 시각과 보관 조건을 확인하세요.");
    }
}
