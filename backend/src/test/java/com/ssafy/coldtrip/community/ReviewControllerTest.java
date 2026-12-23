package com.ssafy.coldtrip.community;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.coldtrip.community.controller.ReviewController;
import com.ssafy.coldtrip.community.dto.ReviewDto;
import com.ssafy.coldtrip.community.mapper.ReviewMapper;
import com.ssafy.coldtrip.community.service.DisabledReviewTagClassifier;
import com.ssafy.coldtrip.community.service.ReviewClassificationService;
import com.ssafy.coldtrip.community.service.ReviewService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ReviewControllerTest {
    private final ReviewMapper mapper = mock(ReviewMapper.class);
    private final ReviewService service = new ReviewService(mapper,
            new ReviewClassificationService(new DisabledReviewTagClassifier()));
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ReviewController(service)).build();
    private static final String URL = "/api/v1/place-reviews";

    @Test
    void listIsPublicAndHasApiEnvelope() throws Exception {
        when(mapper.spotId("missing")).thenReturn(null);
        when(mapper.spotId("tyo-haneda")).thenReturn(4L);
        when(mapper.list("tyo-haneda")).thenReturn(List.of());
        mvc.perform(get(URL).param("placeId", "tyo-haneda"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray());
        mvc.perform(get(URL)).andExpect(status().isBadRequest());
        mvc.perform(get(URL).param("placeId", "missing")).andExpect(status().isNotFound());
    }

    @Test
    void placesArePublicAndIncludeSharedReviewSummary() throws Exception {
        when(mapper.placeSummaries()).thenReturn(List.of(new ReviewDto.PlaceSummary(
                "CUSTOM:abc", 12, "도쿄역", "TOKYO", "도쿄 지요다구", "airport", true, 2, "냉방이 좋아요", null)));
        mvc.perform(get(URL + "/places"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].placeId").value("CUSTOM:abc"))
                .andExpect(jsonPath("$.data[0].spotId").value(12))
                .andExpect(jsonPath("$.data[0].name").value("도쿄역"))
                .andExpect(jsonPath("$.data[0].type").value("airport"))
                .andExpect(jsonPath("$.data[0].warning").value(true))
                .andExpect(jsonPath("$.data[0].count").value(2))
                .andExpect(jsonPath("$.data[0].latestContent").value("냉방이 좋아요"));
    }

    @Test
    void creationRequiresLoginAndValidContent() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                .content("{\"placeId\":\"tyo-haneda\",\"content\":\"후기\"}"))
                .andExpect(status().isUnauthorized());
        when(mapper.spotId("tyo-haneda")).thenReturn(4L);
        mvc.perform(post(URL).principal(() -> "7").contentType(MediaType.APPLICATION_JSON)
                .content("{\"placeId\":\"tyo-haneda\",\"content\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsCreatedReviewAndOwnerCanDelete() throws Exception {
        ReviewDto.ReviewRow row = new ReviewDto.ReviewRow(9, "tyo-haneda", 7, "여행자",
                "후기", "현장 후기", false, "RULE", LocalDateTime.now(), LocalDateTime.now());
        when(mapper.spotId("tyo-haneda")).thenReturn(4L);
        when(mapper.lastId()).thenReturn(9L);
        when(mapper.find(9)).thenReturn(row);
        when(mapper.delete(9, 7)).thenReturn(1);
        mvc.perform(post(URL).principal(() -> "7").contentType(MediaType.APPLICATION_JSON)
                .content("{\"placeId\":\"tyo-haneda\",\"content\":\"후기\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.id").value(9))
                .andExpect(jsonPath("$.data.tags[0]").value("현장 후기"));
        mvc.perform(patch(URL + "/9").principal(() -> "8").contentType(MediaType.APPLICATION_JSON)
                .content("{\"content\":\"다른 회원\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));
        mvc.perform(delete(URL + "/9").principal(() -> "7")).andExpect(status().isNoContent());
        mvc.perform(delete(URL + "/none").principal(() -> "7")).andExpect(status().isBadRequest());
    }
}
