package com.ssafy.coldtrip.simulation.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class StopJsonTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void preservesTimelineDisplayMetadata() throws Exception {
        var stop = new Stop(new Location(35.67, 139.77), 10, 8L,
                "해운대해수욕장", "OUTDOOR", "/images/beach.jpg");

        var serialized = json.writeValueAsString(stop);

        assertThat(serialized).contains("\"title\":\"해운대해수욕장\"");
        assertThat(serialized).contains("\"placeType\":\"OUTDOOR\"");
        assertThat(serialized).contains("\"imageUrl\":\"/images/beach.jpg\"");
    }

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
