package com.ssafy.coldtrip.simulation;

import com.ssafy.coldtrip.simulation.ColdChainTimelineService.AirportRisk;
import com.ssafy.coldtrip.simulation.TemperatureService.Sample;
import java.time.LocalDateTime;
import java.util.List;

/** 최상위는 변경 후 결과다. 기존 동선이 있으면 before와 비교할 수 있다. */
public record SimulationResult(AirportRisk verdict, LocalDateTime arrivalAt, long airportMarginMin,
                               AirportRisk airportRisk, boolean freezeRisk, boolean belowRange, boolean heatRisk,
                               double minTempC, double maxTempC, List<Sample> samples,
                               boolean customsApplicable, boolean customsCompliant,
                               boolean degradedMode, SimulationResult before) { }
