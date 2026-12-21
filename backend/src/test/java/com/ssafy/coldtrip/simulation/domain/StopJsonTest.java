package com.ssafy.coldtrip.simulation.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class StopJsonTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void keepsThePreviousJsonShapeWhenNoPlaceIdIsConnected() throws Exception {
        var withoutPlaceId = json.writeValueAsString(
                new Stop(new Location(35.67, 139.77), 10));
        var withPlaceId = json.writeValueAsString(
                new Stop(new Location(35.67, 139.77), 10, 8L));

        assertThat(withoutPlaceId).doesNotContain("placeId");
        assertThat(withPlaceId).contains("\"placeId\":8");
    }
}
