package com.ssafy.coldtrip.simulation.domain;

import java.math.BigDecimal;

/** 해외에서 취득한 일반 물품 합계. 엔화로 따로 입력한 금액은 달러 합계에서 제외한다. */
public record Purchases(BigDecimal totalUsd, BigDecimal additionalJpy) {
    public Purchases {
        if (totalUsd == null || additionalJpy == null || totalUsd.signum() < 0 || additionalJpy.signum() < 0) {
            throw new IllegalArgumentException("구매 금액은 0 이상이어야 합니다.");
        }
    }
}
