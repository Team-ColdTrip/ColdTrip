package com.ssafy.coldtrip.external.adapter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Frankfurter 무료 환율 API를 통해 1달러당 엔화 환율을 조회한 뒤 1엔당 달러 금액으로 변환합니다.
 */
@Component
public class FrankfurterExchangeClient {

    private static final int RATE_SCALE = 8;

    private final RestClient restClient;

    @Autowired
    public FrankfurterExchangeClient(
            RestClient.Builder builder,
            @Value("${coldtrip.external.exchange-base-url:https://api.frankfurter.app}") String baseUrl,
            @Value("${coldtrip.external.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${coldtrip.external.read-timeout-ms:3000}") int readTimeoutMs) {
        this(ExternalRestClients.build(builder, baseUrl, connectTimeoutMs, readTimeoutMs));
    }

    FrankfurterExchangeClient(RestClient restClient) {
        this.restClient = restClient;
    }

    /**
     * 1엔당 미국 달러(USD/JPY) 환율을 소수점 아래 8자리(HALF_UP)로 계산해 반환합니다.
     */
    public BigDecimal fetchJpyToUsdRate() {
        FrankfurterResponse response = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/latest")
                        .queryParam("from", "USD")
                        .queryParam("to", "JPY")
                        .build())
                .retrieve()
                .body(FrankfurterResponse.class);

        if (response == null || response.rates() == null) {
            throw new IllegalStateException("환율 API 응답이 비어 있습니다.");
        }
        BigDecimal jpyPerUsd = response.rates().get("JPY");
        if (jpyPerUsd == null || jpyPerUsd.signum() <= 0) {
            throw new IllegalStateException("유효하지 않은 JPY 환율 값입니다.");
        }
        return BigDecimal.ONE.divide(jpyPerUsd, RATE_SCALE, RoundingMode.HALF_UP);
    }

    record FrankfurterResponse(Map<String, BigDecimal> rates) {
    }
}
