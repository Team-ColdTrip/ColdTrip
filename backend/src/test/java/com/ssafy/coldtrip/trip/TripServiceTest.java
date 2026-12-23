package com.ssafy.coldtrip.trip;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.external.port.ExchangeRateInfo;
import com.ssafy.coldtrip.external.port.ExternalDataPort;
import com.ssafy.coldtrip.external.port.RouteInfo;
import com.ssafy.coldtrip.external.port.WeatherInfo;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.service.ColdChainTimelineService;
import com.ssafy.coldtrip.simulation.service.TemperatureService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

class TripServiceTest {
    private static final String INPUT = """
            {
              "cityCode": "TOKYO",
              "mode": "PICKUP_RETURN",
              "departureAt": "2026-12-14T10:00:00",
              "schedule": {
                "recommendedArrival": "2026-12-14T11:00:00",
                "checkInDeadline": "2026-12-14T12:00:00"
              },
              "flightAt": "2026-12-14T13:00:00",
              "flightToHomeMinutes": 60,
              "carriedMinutes": 0,
              "conditions": {
                "initialC": 5, "lowerC": 2, "upperC": 8,
                "packC": 5, "packMinutes": 240, "halfMinutes": 60
              },
              "purchases": {"totalUsd": 790, "additionalJpy": 100},
              "route": {
                "pickupIndex": 0,
                "itinerary": {
                  "start": {"latitude": 35.68, "longitude": 139.76},
                  "stops": [
                    {"location": {"latitude": 35.67, "longitude": 139.77}, "stayMinutes": 10}
                  ],
                  "airport": {"latitude": 35.55, "longitude": 139.78}
                }
              }
            }
            """;
    private final ObjectMapper json = new ObjectMapper();
    private final TripMapper mapper = mock(TripMapper.class);
    private final ExternalDataPort external = mock(ExternalDataPort.class);
    private final TripCalculation calculation = new TripCalculation(external,
            new ColdChainTimelineService(external), new TemperatureService());
    private final TripService service = new TripService(mapper, json, calculation);
    private final SimulationRequest request = json.readValue(INPUT, SimulationRequest.class);
    private TripDto.Result saved;

    @BeforeEach
    void setup() {
        when(external.getForecastTemp("TOKYO", request.departureAt().toLocalDate()))
                .thenReturn(new WeatherInfo(20, false));
        when(external.getJpyToUsdRate()).thenReturn(new ExchangeRateInfo(new BigDecimal("0.007"), false));
        when(external.getRouteTime(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(new RouteInfo(20, false));
        saved = calculation.calculate(request);
        when(mapper.find(1, 5)).thenReturn(new TripSnapshot(5, "Tokyo", INPUT,
                json.writeValueAsString(saved), 0, LocalDateTime.now()));
    }

    @Test
    void savesServerResult() {
        when(mapper.lastId()).thenReturn(5L);
        var result = service.save(1, new TripDto.Create(" Tokyo ", request));
        verify(mapper).insert(eq(1L), eq("Tokyo"), anyString(), eq(json.writeValueAsString(saved)));
        assertEquals(5, result.id());
        assertEquals(TripDto.Status.CURRENT, service.get(1, 5).status());
    }

    @Test
    void savesPersonalizationAndKeepsLegacySnapshotsReadable() {
        var personalization = new TripDto.Personalization("tirzepatide", false, 3, "ice");
        when(mapper.lastId()).thenReturn(5L);

        var result = service.save(1, new TripDto.Create("Tokyo", request, personalization));

        var input = ArgumentCaptor.forClass(String.class);
        verify(mapper).insert(eq(1L), eq("Tokyo"), input.capture(), anyString());
        var root = json.readTree(input.getValue());
        assertThat(root.path("request").path("cityCode").asString()).isEqualTo("TOKYO");
        assertThat(root.path("personalization").path("quantity").asInt()).isEqualTo(3);
        assertEquals(personalization, result.personalization());
        when(mapper.find(1, 5)).thenReturn(new TripSnapshot(5, "Tokyo", input.getValue(),
                json.writeValueAsString(saved), 0, LocalDateTime.now()));
        assertEquals(personalization, service.get(1, 5).personalization());
    }

    @Test
    void legacySnapshotHasNoInventedPersonalization() {
        assertNull(service.get(1, 5).personalization());
    }

    @Test
    void changedRatePreservesOriginal() {
        when(external.getJpyToUsdRate()).thenReturn(new ExchangeRateInfo(new BigDecimal("0.008"), false));
        var detail = service.get(1, 5);
        assertEquals(TripDto.Status.STALE, detail.status());
        assertEquals(saved.report(), detail.report());
    }

    @Test
    void changedWeatherAndUnavailableForecast() {
        when(external.getForecastTemp("TOKYO", request.departureAt().toLocalDate()))
                .thenReturn(new WeatherInfo(25, false), new WeatherInfo(25, true))
                .thenThrow(new IllegalStateException());
        assertEquals(TripDto.Status.STALE, service.get(1, 5).status());
        assertEquals(TripDto.Status.UNKNOWN, service.get(1, 5).status());
        assertEquals(TripDto.Status.UNKNOWN, service.get(1, 5).status());
    }

    @Test
    void updatesTheRouteAndItsServerResultWithOneVersionCheck() throws Exception {
        when(mapper.update(eq(1L), eq(5L), eq(0), eq("부산 수정"), anyString(), anyString()))
                .thenReturn(1);
        var changed = json.readValue(INPUT.replace("35.67", "35.66"), SimulationRequest.class);

        var detail = service.update(1, 5, new TripDto.Update(" 부산 수정 ", changed, 0));

        var savedInput = ArgumentCaptor.forClass(String.class);
        var savedResult = ArgumentCaptor.forClass(String.class);
        verify(mapper).update(eq(1L), eq(5L), eq(0), eq("부산 수정"),
                savedInput.capture(), savedResult.capture());
        var storedRequest = json.readValue(savedInput.getValue(), SimulationRequest.class);
        assertThat(storedRequest.route().itinerary().stops().get(0).location().latitude()).isEqualTo(35.66);
        assertThat(json.readValue(savedResult.getValue(), TripDto.Result.class).report().verdict())
                .isEqualTo(detail.report().verdict());
        assertEquals(1, detail.version());
        assertEquals("부산 수정", detail.title());
        assertEquals(TripDto.Status.CURRENT, detail.status());
        assertEquals(35.66, detail.request().route().itinerary().stops().get(0).location().latitude());
    }

    @Test
    void rejectsAStaleRouteUpdateBeforeRecalculation() throws Exception {
        var changed = json.readValue(INPUT.replace("35.67", "35.66"), SimulationRequest.class);

        var failure = assertThrows(TripService.Failure.class,
                () -> service.update(1, 5, new TripDto.Update("부산 수정", changed, 3)));

        assertEquals(409, failure.status);
        verify(mapper, never()).update(1, 5, 3, "부산 수정",
                json.writeValueAsString(changed), json.writeValueAsString(saved));
    }

    @Test
    void rejectsOldVersionsAndOtherOwners() {
        assertEquals(409, assertThrows(TripService.Failure.class,
                () -> service.rename(1, 5, new TripDto.Rename("New", 3))).status);
        assertEquals(409, assertThrows(TripService.Failure.class, () -> service.delete(1, 5, 3)).status);
        assertEquals(404, assertThrows(TripService.Failure.class, () -> service.get(2, 5)).status);
        assertThrows(IllegalArgumentException.class, () -> service.delete(1, 5, -1));
    }

    @Test
    void ownerAcceptsOnlyRegisteredPositiveNumericPrincipals() {
        when(mapper.findMemberIdById(2L)).thenReturn(2L);

        assertEquals(2L, service.owner(() -> "2"));

        for (String invalid : List.of("", " ", "member@example.com", "9223372036854775808", "0", "-1")) {
            assertUnauthorized(() -> service.owner(() -> invalid));
        }
        when(mapper.findMemberIdById(3L)).thenReturn(null);
        assertUnauthorized(() -> service.owner(() -> "3"));
        assertUnauthorized(() -> service.owner(null));
        assertUnauthorized(() -> service.owner(() -> null));
    }

    private static void assertUnauthorized(org.junit.jupiter.api.function.Executable action) {
        var failure = assertThrows(TripService.Failure.class, action);
        assertEquals(401, failure.status);
        assertEquals("ERR_UNAUTHORIZED", failure.code);
    }
}
