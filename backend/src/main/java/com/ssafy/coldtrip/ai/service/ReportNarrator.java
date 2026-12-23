package com.ssafy.coldtrip.ai.service;

import java.util.Optional;

/** 외부 모델이 없거나 사용할 수 없으면 빈 값을 돌려준다. */
public interface ReportNarrator {

    Optional<ReportNarration> diagnose(ReportNarrationContext context);

    Optional<ReportAnswer> answer(ReportQuestionContext context);
}
