package com.ssafy.coldtrip.ai.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.trip.StoredTripInput;
import com.ssafy.coldtrip.trip.TripDto;
import com.ssafy.coldtrip.trip.TripMapper;
import com.ssafy.coldtrip.trip.TripSnapshot;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class SavedTripPlanRepositoryTest {
    private final ObjectMapper json = new ObjectMapper();
    private final TripMapper trips = mock(TripMapper.class);
    private final TripPlanSnapshot fixture = FixtureTripPlanConfiguration.busanFixture(9001, 2);
    private final SavedTripPlanRepository repository = new SavedTripPlanRepository(
            trips, json, new FixtureTripPlanRepository(fixture));

    @Test
    void returnsTheMembersSavedRouteWithItsCurrentVersion() {
        String input = json.writeValueAsString(fixture.request());
        when(trips.find(2, 41)).thenReturn(new TripSnapshot(
                41, "내 부산 여행", input, "{}", 7, LocalDateTime.of(2026, 12, 21, 10, 0)));

        var found = repository.findOwned(41, 2);

        assertThat(found.planId()).isEqualTo(41);
        assertThat(found.ownerId()).isEqualTo(2);
        assertThat(found.version()).isEqualTo(7);
        assertThat(found.title()).isEqualTo("내 부산 여행");
        assertThat(found.request()).isEqualTo(fixture.request());
        assertThat(found.inputType()).isEqualTo(TripPlanSnapshot.InputType.PLAN);
        verify(trips).find(2, 41);
    }

    @Test
    void readsTheWrappedInputSavedWithPersonalization() {
        var personalization = new TripDto.Personalization("tirzepatide", false, 8, "ice");
        String input = new StoredTripInput(fixture.request(), personalization).write(json);
        when(trips.find(2, 42)).thenReturn(new TripSnapshot(
                42, "후쿠오카 일정", input, "{}", 2, LocalDateTime.of(2026, 12, 23, 11, 0)));

        var found = repository.findOwned(42, 2);

        assertThat(found.request()).isEqualTo(fixture.request());
        assertThat(found.version()).isEqualTo(2);
        assertThat(found.inputType()).isEqualTo(TripPlanSnapshot.InputType.PLAN);
    }

    @Test
    void usesTheFixtureOnlyWhenTheOwnedSavedTripDoesNotExist() {
        assertThat(repository.findOwned(9001, 2)).isSameAs(fixture);
        assertThat(repository.findOwned(9001, 3)).isNull();
        assertThat(repository.findOwned(9002, 2)).isNull();
        verify(trips).find(3, 9001);
    }
}
