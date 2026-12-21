package com.ssafy.coldtrip.place.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.coldtrip.global.config.SecurityConfig;
import com.ssafy.coldtrip.place.adapter.TourApiPlaceClient;
import com.ssafy.coldtrip.place.dto.PlaceSearchResult;
import com.ssafy.coldtrip.place.service.PlaceSearchService;
import jakarta.servlet.Filter;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@SpringJUnitWebConfig(PlaceSearchTest.WebConfig.class)
class PlaceSearchTest {
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({PlaceController.class, PlaceSearchService.class, PlaceErrorHandler.class, SecurityConfig.class})
    static class WebConfig {
    }

    @MockitoBean
    private TourApiPlaceClient tourApi;

    @MockitoBean(answers = org.mockito.Answers.RETURNS_DEEP_STUBS)
    private com.ssafy.coldtrip.user.security.JwtTokenService tokens;

    @MockitoBean
    private tools.jackson.databind.ObjectMapper json;

    private MockMvc mvc;

    @BeforeEach
    void setUp(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    @Test
    void forwardsDomesticFiltersAndReturnsTourApiIdentityWithoutSignIn() throws Exception {
        when(tourApi.search(26, 12, "해운대")).thenReturn(List.of(
                new PlaceSearchResult(null, "해운대", null, 35, 129, "TOUR_API", null, "123")));

        mvc.perform(get("/api/v1/places").param("city", "busan").param("contentType", "12").param("q", "해운대"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].externalId").value("123"))
                .andExpect(jsonPath("$.data[0].source").value("TOUR_API"));
    }

    @Test
    void listsJejuOrAllRegionsWithoutKeyword() throws Exception {
        mvc.perform(get("/api/v1/places").param("city", "JEJU"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/places"))
                .andExpect(status().isOk());

        verify(tourApi).search(50, null, null);
        verify(tourApi).search(null, null, null);
    }

    @Test
    void rejectsInvalidFiltersAndSkipsUnsupportedRegions() throws Exception {
        mvc.perform(get("/api/v1/places").param("contentType", "text"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION_FAILED"));
        mvc.perform(get("/api/v1/places").param("q", " "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION_FAILED"));
        mvc.perform(get("/api/v1/places").param("city", "TOKYO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isEmpty());

        verifyNoInteractions(tourApi);
    }

    @Test
    void returnsServiceUnavailableWhenTourApiFails() throws Exception {
        when(tourApi.search(null, null, "서울"))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "국내 장소 검색에 연결할 수 없어요."));

        mvc.perform(get("/api/v1/places").param("q", "서울"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("ERR_SERVICE_UNAVAILABLE"));
    }
}
