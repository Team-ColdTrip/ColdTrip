package com.ssafy.coldtrip.ai.service;

import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 기본 서버 실행에서는 모델을 호출하지 않고 Java 비교 결과만 제공한다. */
@Component
@Profile("!ai-live")
public class DisabledRouteCoachNarrator implements RouteCoachNarrator {

    @Override
    public Optional<RouteCoachNarration> explain(NarrationContext context) {
        return Optional.empty();
    }
}
