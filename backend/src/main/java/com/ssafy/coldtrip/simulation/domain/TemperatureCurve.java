package com.ssafy.coldtrip.simulation.domain;

import java.util.List;

/** 위험은 모의 온도의 기준 이탈을 뜻하며 실제 의약품 상태를 보증하지 않는다. */
public record TemperatureCurve(List<TemperatureSample> samples, double minTempC, double maxTempC,
                    boolean freezeRisk, boolean belowRange, boolean heatRisk) { }
