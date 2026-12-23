package com.ssafy.coldtrip.ai.service;

import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 기본 프로필에서는 외부 모델을 호출하지 않고 결정론적 문구를 쓴다. */
@Component
@Profile("!ai-live")
public class DisabledReportNarrator implements ReportNarrator {

    @Override
    public Optional<ReportNarration> diagnose(ReportNarrationContext context) {
        return Optional.empty();
    }

    @Override
    public Optional<ReportAnswer> answer(ReportQuestionContext context) {
        return Optional.empty();
    }
}
