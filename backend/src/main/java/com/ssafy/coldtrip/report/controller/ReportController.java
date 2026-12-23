package com.ssafy.coldtrip.report.controller;

import com.ssafy.coldtrip.global.exception.ErrorResponse;
import com.ssafy.coldtrip.global.response.ApiResponse;
import com.ssafy.coldtrip.report.dto.ReportDto;
import com.ssafy.coldtrip.report.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    /** 여정을 서버에서 다시 계산하고 AI 진단·장비 추천·체크리스트·원클릭 수정을 돌려준다. */
    @Operation(summary = "안전 리포트 AI 진단과 장비 추천",
            description = "인증이 필요합니다. 시뮬레이션 요청과 약·보냉 장비 선택을 보내면 서버가 다시 계산해 "
                    + "Java 근거와 검색된 출처 안에서 설명합니다. 모델을 쓸 수 없으면 결정론적 문구와 FALLBACK을 반환합니다.")
    @PostMapping("/advice")
    public ApiResponse<ReportDto.Advice> advice(@RequestBody ReportDto.Request body) {
        return new ApiResponse<>(service.advice(body));
    }

    /** 리포트 화면의 궁금한 점 질문에 같은 사실·출처로 답한다. */
    @Operation(summary = "안전 리포트 AI 질문 답변",
            description = "인증이 필요합니다. 리포트와 같은 여정·약·장비 선택과 질문을 보냅니다.")
    @PostMapping("/questions")
    public ApiResponse<ReportDto.Answer> answer(@RequestBody ReportDto.QuestionRequest body) {
        return new ApiResponse<>(service.answer(body));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, IllegalArgumentException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse invalidRequest() {
        return new ErrorResponse("ERR_VALIDATION_FAILED", "리포트 요청과 여정 조건을 확인하세요.");
    }
}
