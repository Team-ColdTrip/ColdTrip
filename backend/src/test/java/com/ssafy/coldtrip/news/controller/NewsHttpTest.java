package com.ssafy.coldtrip.news.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import com.ssafy.coldtrip.news.dto.NewsDto;
import com.ssafy.coldtrip.news.mapper.NewsMapper;
import com.ssafy.coldtrip.user.domain.User;
import com.ssafy.coldtrip.user.mapper.UserMapper;
import com.ssafy.coldtrip.user.security.JwtTokenService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = "coldtrip.security.jwt.secret=" + NewsHttpTest.JWT_SECRET)
class NewsHttpTest {
    static final String JWT_SECRET = "coldtrip-fake-jwt-key-for-automated-tests";
    private static final String URL = "/api/v1/news";

    @Autowired
    private WebApplicationContext application;
    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurity;
    @Autowired
    private JwtTokenService tokens;
    @MockitoBean
    private UserMapper users;
    @MockitoBean
    private NewsMapper news;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(application).addFilters(springSecurity).build();
        var time = LocalDateTime.of(2026, 12, 18, 8, 0);
        when(users.isActive(1, 0)).thenReturn(true);
        when(news.findLatest("BUSAN", 5)).thenReturn(List.of(new NewsDto.Item(
                7, "BUSAN", "부산 여행 안내", "https://www.gov.uk/news/7",
                "GOV.UK", time, time.plusHours(1))));
    }

    @Test
    void listsPublishedNewsForAnAuthenticatedMember() throws Exception {
        mockMvc.perform(get(URL).param("cityCode", "busan").header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(7))
                .andExpect(jsonPath("$.data[0].title").value("부산 여행 안내"))
                .andExpect(jsonPath("$.data[0].url").value("https://www.gov.uk/news/7"))
                .andExpect(jsonPath("$.data[0].source").value("GOV.UK"))
                .andExpect(jsonPath("$.data[0].publishedAt").isString())
                .andExpect(jsonPath("$.data[0].collectedAt").isString());
    }

    @Test
    void allowsAnonymousNewsAndRejectsInvalidQueryValues() throws Exception {
        mockMvc.perform(get(URL).param("cityCode", "BUSAN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(7));
        mockMvc.perform(get(URL).header("Authorization", "Bearer " + token()).param("cityCode", "busan!"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION_FAILED"));
        mockMvc.perform(get(URL).header("Authorization", "Bearer " + token()).param("limit", "0"))
                .andExpect(status().isBadRequest());
    }

    private String token() {
        var user = new User("member@example.test", "여행자", "not-used");
        ReflectionTestUtils.setField(user, "id", 1L);
        return tokens.issue(user).accessToken();
    }
}
