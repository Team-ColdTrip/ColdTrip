package com.ssafy.coldtrip.ai.service;

import java.util.List;

import com.ssafy.coldtrip.ai.plan.TripPlanSnapshot;
import com.ssafy.coldtrip.ai.tool.SpotCandidate;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;

public record NarrationContext(String question, TripPlanSnapshot plan, SpotCandidate selected,
                               SimulationResponse comparison, List<RegulationSource> sources) {
}
