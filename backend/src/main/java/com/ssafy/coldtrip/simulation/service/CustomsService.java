package com.ssafy.coldtrip.simulation.service;

import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.simulation.domain.City;
import com.ssafy.coldtrip.simulation.domain.CustomsResult;
import com.ssafy.coldtrip.simulation.domain.Purchases;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;

@Service
public class CustomsService {
    // 관세청 여행자 휴대품 통관 일반 면세범위. 의약품 반입 허가 여부는 별도 확인한다.
    private static final BigDecimal LIMIT_USD = new BigDecimal("800");
    private final ExternalDataPort external;

    public CustomsService(ExternalDataPort external) {
        this.external = external;
    }

    /** 국내는 면세 검사를 생략하고, 해외는 엔화 구매액이 있을 때만 환율을 조회한다. */
    public CustomsResult evaluate(City city, Purchases purchases) {
        if (city == City.BUSAN) {
            return new CustomsResult(false, true, false);
        }
        BigDecimal total = purchases.totalUsd();
        boolean fallback = false;
        if (purchases.additionalJpy().signum() > 0) {
            var rate = external.getJpyToUsdRate();
            if (rate.usdPerJpy().signum() <= 0) {
                throw new IllegalStateException("환율은 양수여야 합니다.");
            }
            total = total.add(purchases.additionalJpy().multiply(rate.usdPerJpy()));
            fallback = rate.degradedMode();
        }
        return new CustomsResult(true, total.compareTo(LIMIT_USD) <= 0, fallback);
    }
}
