package com.ssafy.coldtrip.simulation.domain;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 한 시점의 예상 약 온도다.
 *
 * @param elapsedMinutes 각 동선에서 약을 휴대하기 시작한 시점부터 센 경과 시간(분)
 * @param temperatureC 해당 시점의 예상 온도(섭씨)
 */
public record TemperatureSample(
        @Schema(description = "각 동선에서 약을 휴대하기 시작한 시점부터 센 경과 시간(분). 수속 마감을 놓친 경우 대체 항공편을 기다리는 시간은 포함하지 않는다.",
                example = "0")
        int elapsedMinutes,
        @Schema(description = "해당 시점의 예상 약 온도(℃)", example = "5.0")
        double temperatureC) { }
