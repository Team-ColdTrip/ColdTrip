package com.ssafy.coldtrip.external.port;

import java.math.BigDecimal;

/**
 * 엔화 금액을 미국 달러로 환산하는 데 필요한 환율을 전달하는 DTO입니다.
 * 엔화 금액에 {@code usdPerJpy}를 곱하면 미국 달러 금액이 됩니다.
 * 외부 API가 1달러당 엔화 금액을 반환하면, 어댑터는 {@code BigDecimal}로 역수를 계산합니다.
 * 계산 시 소수점 아래 8자리(scale 8)와 {@link java.math.RoundingMode#HALF_UP}을 적용합니다.
 * 예를 들어 1달러가 145엔이면 {@code usdPerJpy}에 {@code 0.00689655}를 담습니다.
 *
 * @param usdPerJpy 일본 엔화 1엔당 미국 달러 금액
 * @param degradedMode 기본 환율 등의 대체값이면 {@code true}, 정상 조회값 또는 정상 캐시값이면 {@code false}
 */
public record ExchangeRateInfo(BigDecimal usdPerJpy, boolean degradedMode) {
}
