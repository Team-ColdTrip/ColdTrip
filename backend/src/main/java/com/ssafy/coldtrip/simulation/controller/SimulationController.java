package com.ssafy.coldtrip.simulation.controller;

import com.ssafy.coldtrip.global.exception.ErrorResponse;
import com.ssafy.coldtrip.global.response.ApiResponse;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import com.ssafy.coldtrip.simulation.service.SimulateTrip;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SimulationController {
    private static final String PICKUP_EXAMPLE = """
            {
              "cityCode": "TOKYO",
              "mode": "PICKUP_RETURN",
              "departureAt": "2026-12-14T10:00:00",
              "schedule": {
                "recommendedArrival": "2026-12-14T11:00:00",
                "checkInDeadline": "2026-12-14T12:00:00"
              },
              "flightAt": "2026-12-14T13:00:00",
              "flightToHomeMinutes": 60,
              "carriedMinutes": 0,
              "conditions": {
                "initialC": 5, "lowerC": 2, "upperC": 8,
                "packC": 5, "packMinutes": 240, "halfMinutes": 60
              },
              "purchases": {"totalUsd": 790, "additionalJpy": 100},
              "route": {
                "pickupIndex": 0,
                "itinerary": {
                  "start": {"latitude": 35.68, "longitude": 139.76},
                  "stops": [
                    {"location": {"latitude": 35.67, "longitude": 139.77}, "stayMinutes": 10}
                  ],
                  "airport": {"latitude": 35.55, "longitude": 139.78}
                }
              }
            }
            """;

    private final SimulateTrip service;

    public SimulationController(SimulateTrip service) {
        this.service = service;
    }

    /** 입력한 동선을 계산해 반환한다. 여행 저장은 별도 요청으로 처리한다. */
    @Operation(summary = "귀국 동선의 온도·공항 마감·면세 위험 계산",
            description = "인증이 필요합니다. 시각은 출발 도시 기준이며 pickupIndex는 0부터 시작합니다. "
                    + "기존 동선을 before에 추가하면 변경 전후를 비교합니다. 온도는 모의 계산값입니다.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = SimulationRequest.class),
                            examples = @ExampleObject(name = "도쿄 현지 수령", value = PICKUP_EXAMPLE))))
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
