package com.ssafy.coldtrip.ai.tool;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.ssafy.coldtrip.ai.plan.TripPlanSnapshot;
import com.ssafy.coldtrip.simulation.domain.Location;
import com.ssafy.coldtrip.simulation.domain.Stop;
import com.ssafy.coldtrip.simulation.domain.TravelMode;
import org.springframework.stereotype.Component;

/** 현재 계획에 없는 같은 도시의 실내 장소를 최대 세 곳 찾는다. */
@Component
public class SearchAlternativePlacesTool {
    static final int MAX_CANDIDATES = 3;
    private final AlternativePlaceMapper mapper;

    public SearchAlternativePlacesTool(AlternativePlaceMapper mapper) {
        this.mapper = mapper;
    }

    public List<SpotCandidate> search(TripPlanSnapshot plan, int replaceStopIndex) {
        var request = plan.request();
        var itinerary = request.route().itinerary();
        requireReplaceableStop(request, replaceStopIndex);

        Set<Long> usedPlaceIds = new HashSet<>();
        itinerary.stops().stream()
                .map(Stop::placeId)
                .filter(Objects::nonNull)
                .forEach(usedPlaceIds::add);
        List<Location> usedLocations = new ArrayList<>();
        usedLocations.add(itinerary.start());
        usedLocations.add(itinerary.airport());
        usedLocations.addAll(itinerary.stops().stream().map(Stop::location).toList());

        Location target = itinerary.stops().get(replaceStopIndex).location();
        List<SpotCandidate> ordered = mapper.findIndoorPlaces(request.cityCode().name()).stream()
                .filter(candidate -> candidate.placeId() > 0)
                .filter(candidate -> validLocation(candidate.latitude(), candidate.longitude()))
                .filter(candidate -> !usedPlaceIds.contains(candidate.placeId()))
                .filter(candidate -> usedLocations.stream().noneMatch(location -> samePoint(location, candidate)))
                .sorted((left, right) -> Double.compare(distance(target, left), distance(target, right)))
                .toList();

        Set<Long> resultIds = new HashSet<>();
        List<SpotCandidate> result = new ArrayList<>();
        for (SpotCandidate candidate : ordered) {
            if (resultIds.add(candidate.placeId())) {
                result.add(candidate);
            }
            if (result.size() == MAX_CANDIDATES) {
                break;
            }
        }
        return List.copyOf(result);
    }

    static void requireReplaceableStop(com.ssafy.coldtrip.simulation.dto.SimulationRequest request,
            int replaceStopIndex) {
        if (replaceStopIndex < 0 || replaceStopIndex >= request.route().itinerary().stops().size()) {
            throw new IllegalArgumentException("교체할 경유지 번호가 현재 동선 범위를 벗어났습니다.");
        }
        if (request.mode() == TravelMode.PICKUP_RETURN
                && Integer.valueOf(replaceStopIndex).equals(request.route().pickupIndex())) {
            throw new IllegalArgumentException("수령지는 실내 대안으로 교체할 수 없습니다.");
        }
    }

    private static boolean validLocation(double latitude, double longitude) {
        return latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180;
    }

    private static boolean samePoint(Location location, SpotCandidate candidate) {
        return Math.abs(location.latitude() - candidate.latitude()) < 0.000001
                && Math.abs(location.longitude() - candidate.longitude()) < 0.000001;
    }

    private static double distance(Location target, SpotCandidate candidate) {
        double latitude = target.latitude() - candidate.latitude();
        double longitude = (target.longitude() - candidate.longitude())
                * Math.cos(Math.toRadians(target.latitude()));
        return latitude * latitude + longitude * longitude;
    }
}
