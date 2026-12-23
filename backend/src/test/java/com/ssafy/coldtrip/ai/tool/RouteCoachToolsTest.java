package com.ssafy.coldtrip.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.ssafy.coldtrip.ai.plan.FixtureTripPlanConfiguration;
import com.ssafy.coldtrip.ai.plan.TripPlanSnapshot;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import com.ssafy.coldtrip.simulation.service.SimulateTrip;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RouteCoachToolsTest {

    private final AlternativePlaceMapper mapper = mock(AlternativePlaceMapper.class);
    private final SimulateTrip simulator = mock(SimulateTrip.class);
    private final TripPlanSnapshot plan = new FixtureTripPlanConfiguration()
            .fixtureTripPlanRepository(9001, 2).findOwned(9001, 2);

    @Test
    void findsNearestNewIndoorPlacesAndExcludesExistingPoints() {
        when(mapper.findIndoorPlaces("BUSAN")).thenReturn(List.of(
                new SpotCandidate(4, "기존 수령지", 35.1578, 129.0596),
                new SpotCandidate(5, "공항", 35.1710, 128.9460),
                new SpotCandidate(6, "기존 야외지와 같은 장소 번호", 35.1601, 129.1602),
                new SpotCandidate(10, "먼 곳", 35.2000, 129.2000),
                new SpotCandidate(9, "세 번째", 35.1700, 129.1300),
                new SpotCandidate(7, "가장 가까운 곳", 35.1600, 129.1600),
                new SpotCandidate(8, "두 번째", 35.1666, 129.1372)));

        var found = new SearchAlternativePlacesTool(mapper).search(plan, 1);

        assertThat(found).extracting(SpotCandidate::placeId).containsExactly(7L, 8L, 9L);
    }

    @Test
    void refusesPickupAndOutOfRangeIndexes() {
        var tool = new SearchAlternativePlacesTool(mapper);

        assertThrows(IllegalArgumentException.class, () -> tool.search(plan, 0));
        assertThrows(IllegalArgumentException.class, () -> tool.search(plan, 2));
        assertThrows(IllegalArgumentException.class, () -> tool.search(plan, -1));
    }

    @Test
    void replacesOnlyAnAllowedCandidateAndKeepsTheOriginalPlanAsBefore() {
        var compare = mock(SimulationResponse.class);
        when(simulator.simulate(any(SimulationRequest.class))).thenReturn(compare);
        var candidate = new SpotCandidate(8, "부산시립미술관", 35.1666, 129.1372);

        var result = new ReevaluateColdChainRouteTool(simulator)
                .reevaluate(plan, 1, List.of(candidate), candidate.placeId());

        var request = ArgumentCaptor.forClass(SimulationRequest.class);
        verify(simulator).simulate(request.capture());
        assertThat(result).isSameAs(compare);
        assertThat(request.getValue().before().itinerary().stops().get(1).location())
                .isEqualTo(plan.request().route().itinerary().stops().get(1).location());
        var changed = request.getValue().route();
        assertThat(changed.itinerary().stops().get(1).location().latitude()).isEqualTo(35.1666);
        assertThat(changed.itinerary().stops().get(1).location().longitude()).isEqualTo(129.1372);
        assertThat(changed.itinerary().stops().get(1).stayMinutes())
                .isEqualTo(plan.request().route().itinerary().stops().get(1).stayMinutes());
        assertThat(changed.itinerary().stops().get(1).placeId()).isEqualTo(candidate.placeId());
        assertThat(changed.pickupIndex()).isEqualTo(plan.request().route().pickupIndex());
        assertThat(changed.itinerary().start()).isEqualTo(plan.request().route().itinerary().start());
        assertThat(changed.itinerary().airport()).isEqualTo(plan.request().route().itinerary().airport());
    }

    @Test
    void rejectsCandidateThatWasNotReturnedBySearch() {
        var tool = new ReevaluateColdChainRouteTool(simulator);
        var allowed = new SpotCandidate(8, "부산시립미술관", 35.1666, 129.1372);

        assertThrows(IllegalArgumentException.class, () -> tool.reevaluate(plan, 1, List.of(allowed), 999));
    }

    @Test
    void calculatesOriginalWithoutBeforeRoute() {
        when(simulator.simulate(any(SimulationRequest.class))).thenReturn(mock(SimulationResponse.class));

        new ReevaluateColdChainRouteTool(simulator).calculateOriginal(plan);

        var request = ArgumentCaptor.forClass(SimulationRequest.class);
        verify(simulator).simulate(request.capture());
        assertThat(request.getValue().before()).isNull();
        assertThat(request.getValue().route()).isEqualTo(plan.request().route());
    }
}
