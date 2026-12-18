package com.ssafy.coldtrip.news.controller;

import java.util.List;

import com.ssafy.coldtrip.global.response.ApiResponse;
import com.ssafy.coldtrip.news.dto.NewsDto;
import com.ssafy.coldtrip.news.service.NewsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/news")
public class NewsController {
    private final NewsService service;

    public NewsController(NewsService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<NewsDto.Item>> latest(
            @RequestParam(required = false) String cityCode,
            @RequestParam(defaultValue = "5") int limit) {
        return new ApiResponse<>(service.latest(cityCode, limit));
    }
}
