package com.ssafy.coldtrip.trip;

import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import tools.jackson.databind.ObjectMapper;

/**
 * saved_trip.input_snapshot에 저장된 입력을 읽고 쓴다.
 * 개인화 값이 추가되기 전의 평면 SimulationRequest JSON도 계속 읽는다.
 */
public record StoredTripInput(SimulationRequest request, TripDto.Personalization personalization) {

    public static StoredTripInput read(ObjectMapper json, String inputJson) {
        var root = json.readTree(inputJson);
        if (root.has("request")) {
            return new StoredTripInput(
                    json.treeToValue(root.get("request"), SimulationRequest.class),
                    root.has("personalization")
                            ? json.treeToValue(root.get("personalization"), TripDto.Personalization.class)
                            : null);
        }
        return new StoredTripInput(json.readValue(inputJson, SimulationRequest.class), null);
    }

    public String write(ObjectMapper json) {
        if (personalization == null) {
            return json.writeValueAsString(request);
        }
        return json.writeValueAsString(this);
    }
}
