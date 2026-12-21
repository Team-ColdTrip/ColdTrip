package com.ssafy.coldtrip.news.service;

import java.util.List;
import java.util.Locale;

import com.ssafy.coldtrip.news.dto.NewsDto;
import com.ssafy.coldtrip.news.mapper.NewsMapper;
import org.springframework.stereotype.Service;

@Service
public class NewsService {
    private final NewsMapper mapper;

    public NewsService(NewsMapper mapper) {
        this.mapper = mapper;
    }

    public List<NewsDto.Item> latest(String cityCode, int limit) {
        if (limit < 1 || limit > 20) {
            throw new IllegalArgumentException("뉴스 개수는 1개 이상 20개 이하로 요청해 주세요.");
        }
        String city = cityCode == null || cityCode.isBlank() ? null
                : cityCode.strip().toUpperCase(Locale.ROOT);
        if (city != null && !city.matches("[A-Z][A-Z0-9_]{1,15}")) {
            throw new IllegalArgumentException("도시 코드를 확인해 주세요.");
        }
        return mapper.findLatest(city, limit);
    }
}
