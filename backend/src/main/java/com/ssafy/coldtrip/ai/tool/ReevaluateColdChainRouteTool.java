package com.ssafy.coldtrip.ai.tool;

import java.util.ArrayList;
import java.util.List;

import com.ssafy.coldtrip.ai.plan.TripPlanSnapshot;
import com.ssafy.coldtrip.simulation.domain.Itinerary;
import com.ssafy.coldtrip.simulation.domain.Location;
import com.ssafy.coldtrip.simulation.domain.SimulationRoute;
import com.ssafy.coldtrip.simulation.domain.Stop;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import com.ssafy.coldtrip.simulation.service.SimulateTrip;
import org.springframework.stereotype.Component;

/** 후보가 검색 결과에 있을 때만 원본 동선을 복사해 Java 엔진으로 전후를 다시 계산한다. */
@Component
public class ReevaluateColdChainRouteTool {
    private final SimulateTrip simulator;

    public ReevaluateColdChainRouteTool(SimulateTrip simulator) {
        this.simulator = simulator;
    }

    public SimulationResponse calculateOriginal(TripPlanSnapshot plan) {
        SimulationRequest source = plan.request();
        return simulator.simulate(copy(source, source.route(), null));
    }

    public SimulationResponse reevaluate(TripPlanSnapshot plan, int replaceStopIndex,
                                         List<SpotCandidate> allowedCandidates, long candidateId) {
        SpotCandidate candidate = allowedCandidates.stream()
                .filter(allowed -> allowed.placeId() == candidateId)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("검색된 후보 장소만 적용할 수 있습니다."));
        SearchAlternativePlacesTool.requireReplaceableStop(plan.request(), replaceStopIndex);

        SimulationRequest source = plan.request();
        var originalStops = source.route().itinerary().stops();
        List<Stop> changedStops = new ArrayList<>(originalStops);
        int stayMinutes = originalStops.get(replaceStopIndex).stayMinutes();
        changedStops.set(replaceStopIndex,
                new Stop(new Location(candidate.latitude(), candidate.longitude()),
                        stayMinutes, candidate.placeId(), candidate.title(), "INDOOR", null));
        var changedRoute = new SimulationRoute(
                new Itinerary(source.route().itinerary().start(), changedStops,
                        source.route().itinerary().airport()),
                source.route().pickupIndex());

        // before에는 손대지 않은 원래 동선을 넣어 같은 기온과 환율로 비교한다.
        return simulator.simulate(copy(source, changedRoute, source.route()));
    }

    private static SimulationRequest copy(SimulationRequest source, SimulationRoute route,
                                          SimulationRoute before) {
        return new SimulationRequest(source.cityCode(), source.mode(), source.departureAt(),
                source.schedule(), source.flightAt(), source.flightToHomeMinutes(),
                source.carriedMinutes(), source.conditions(), source.purchases(), route, before, source.modifiers());
    }
}
