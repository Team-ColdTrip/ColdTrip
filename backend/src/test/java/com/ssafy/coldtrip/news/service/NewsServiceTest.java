package com.ssafy.coldtrip.news.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.ssafy.coldtrip.news.mapper.NewsMapper;
import org.junit.jupiter.api.Test;

class NewsServiceTest {

    @Test
    void uppercasesCityAndDelegatesLatestQuery() {
        var mapper = mock(NewsMapper.class);
        when(mapper.findLatest("BUSAN", 5)).thenReturn(List.of());

        assertThat(new NewsService(mapper).latest(" busan ", 5)).isEmpty();
        verify(mapper).findLatest("BUSAN", 5);
    }

    @Test
    void rejectsInvalidCityAndLimit() {
        var service = new NewsService(mock(NewsMapper.class));

        assertThrows(IllegalArgumentException.class, () -> service.latest("busan!", 5));
        assertThrows(IllegalArgumentException.class, () -> service.latest("BUSAN", 0));
        assertThrows(IllegalArgumentException.class, () -> service.latest("BUSAN", 21));
    }
}
