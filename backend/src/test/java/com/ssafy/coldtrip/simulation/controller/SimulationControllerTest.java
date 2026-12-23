package com.ssafy.coldtrip.simulation.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.coldtrip.external.adapter.StubExternalDataAdapter;
import com.ssafy.coldtrip.simulation.service.ColdChainTimelineService;
import com.ssafy.coldtrip.simulation.service.CustomsService;
import com.ssafy.coldtrip.simulation.service.SimulationService;
import com.ssafy.coldtrip.simulation.service.TemperatureService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@DisplayName("시뮬레이션 HTTP 요청과 JSON 응답")
class SimulationControllerTest {
    private static final String URL = "/api/v1/simulations";
    private static final String REQUEST = """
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

    /** 인증 필터와 DB 없이 실제 컨트롤러와 서비스에 가짜 외부 데이터만 연결한다. */
    private MockMvc createMvc() {
        var external = new StubExternalDataAdapter();
        var service = new SimulationService(new ColdChainTimelineService(external),
                new TemperatureService(), new CustomsService(external), external);
        return MockMvcBuilders.standaloneSetup(new SimulationController(service)).build();
    }

    @Test
    @DisplayName("체류를 80분에서 10분으로 줄이면 공항 여유와 차트의 휴대 시간이 각각 70분 늘어난다")
    void comparesRoutesInResponse() throws Exception {
        // given: 현재 동선을 복사해 기존 동선의 체류 시간만 바꾼다.
        var mapper = new ObjectMapper();
        var request = (ObjectNode) mapper.readTree(REQUEST);
        var before = request.get("route").deepCopy();
        var stop = (ObjectNode) before.at("/itinerary/stops/0");
        stop.put("stayMinutes", 80);
        request.set("before", before);

        // when
        var response = createMvc().perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(request)));

        // then: 기존 동선은 마감 시각에 도착하고, 변경 후에는 약을 더 오래 휴대한다.
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.before.verdict").value("DANGER"))
                .andExpect(jsonPath("$.data.before.airportMarginMin").value(0))
                .andExpect(jsonPath("$.data.before.samples[-1].elapsedMinutes").value(140))
                .andExpect(jsonPath("$.data.verdict").value("SAFE"))
                .andExpect(jsonPath("$.data.airportMarginMin").value(70))
                .andExpect(jsonPath("$.data.samples[-1].elapsedMinutes").value(210))
                .andExpect(jsonPath("$.data.samples[0].temperatureC").value(5.0))
                .andExpect(jsonPath("$.data.minTempC").value(5.0))
                .andExpect(jsonPath("$.data.maxTempC").value(5.0));
    }

    @Test
    @DisplayName("공항과 온도가 안전해도 해외 구매 합계가 면세 한도를 넘으면 종합 판정은 주의다")
    void reportsCustomsWarning() throws Exception {
        // given
        String overLimit = REQUEST.replace("\"totalUsd\": 790", "\"totalUsd\": 801");

        // when
        var response = createMvc().perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(overLimit));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customsCompliant").value(false))
                .andExpect(jsonPath("$.data.airportRisk").value("SAFE"))
                .andExpect(jsonPath("$.data.verdict").value("CAUTION"));
    }

    @Test
    @DisplayName("도쿄에서 10시 30분 수령 후 14시 귀가까지 210분의 온도와 공항 여유를 응답한다")
    void returnsSimulation() throws Exception {
        // given
        MockMvc mvc = createMvc();

        // when
        var response = mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(REQUEST));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verdict").value("SAFE"))
                .andExpect(jsonPath("$.data.airportMarginMin").value(70))
                .andExpect(jsonPath("$.data.customsCompliant").value(true))
                .andExpect(jsonPath("$.data.samples[4].elapsedMinutes").value(210))
                .andExpect(jsonPath("$.data.degradedMode").value(true));
    }

    @Test
    @DisplayName("공항에 일찍 도착해도 냉매가 없으면 높은 외기온으로 상한을 넘는다")
    void reportsHeatRisk() throws Exception {
        // given
        String uncooled = REQUEST.replace("\"packMinutes\": 240", "\"packMinutes\": 0");

        // when
        var response = createMvc().perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(uncooled));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.airportRisk").value("SAFE"))
                .andExpect(jsonPath("$.data.heatRisk").value(true))
                .andExpect(jsonPath("$.data.verdict").value("DANGER"));
    }

    @Test
    @DisplayName("체류 시간이 음수인 요청에는 400과 공통 오류 코드를 응답한다")
    void rejectsNegativeStay() throws Exception {
        // given
        String invalid = REQUEST.replace("\"stayMinutes\": 10", "\"stayMinutes\": -1");

        // when
        var response = createMvc().perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(invalid));

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION_FAILED"));
    }
}
