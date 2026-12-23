package com.ssafy.coldtrip.ai.service;

/** Java가 계산한 여정 사실만 모은다. 모델은 이 값과 검색된 출처 밖의 판단을 하지 않는다. */
public record ReportFacts(String cityCode, String cityName, String mode, String medicine, String medicineName,
                          boolean opened, int quantity, String cooler, String coolerName, String verdict,
                          double minTempC, double maxTempC, long airportMarginMin, boolean freezeRisk,
                          boolean heatRisk, boolean customsApplicable, boolean customsCompliant,
                          boolean degradedMode, int totalMinutes, int above8Minutes, int freezeMinutes,
                          boolean includesFlight, int stopCount) { }
