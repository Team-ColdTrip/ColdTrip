package com.ssafy.coldtrip.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.community.dto.HotplaceDto;
import com.ssafy.coldtrip.community.mapper.HotplaceMapper;
import com.ssafy.coldtrip.community.service.HotplaceService;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class HotplaceServiceTest {
    private final HotplaceMapper mapper = mock(HotplaceMapper.class);
    private final HotplaceService service = new HotplaceService(mapper);
    private final Principal owner = () -> "7";
    private final HotplaceDto.Hotplace place = new HotplaceDto.Hotplace(3, 7, "여행자", "BUSAN",
            "해운대 약국", "냉장 보관 가능", "MEDICAL", 35.1, 129.1, null,
            LocalDateTime.now(), LocalDateTime.now());

    @Test
    void createsAndReadsHotplace() {
        when(mapper.lastId()).thenReturn(3L);
        when(mapper.find(3)).thenReturn(place);
        assertThat(service.create(owner, new HotplaceDto.Input("busan", " 해운대 약국 ", " 냉장 보관 가능 ",
                "medical", 35.1, 129.1, null))).isEqualTo(place);
        verify(mapper).insert(7, "BUSAN", "해운대 약국", "냉장 보관 가능", "MEDICAL", 35.1, 129.1, null);
    }

    @Test
    void listsWithNormalizedFilters() {
        when(mapper.list("BUSAN", "MEDICAL")).thenReturn(List.of(place));
        assertThat(service.list("busan", "medical")).containsExactly(place);
        assertThat(assertThrows(ResponseStatusException.class, () -> service.list("bad city", null)).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void onlyOwnerCanUpdateOrDelete() {
        when(mapper.find(3)).thenReturn(place);
        assertThat(assertThrows(ResponseStatusException.class, () -> service.delete(() -> "8", 3)).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        verify(mapper, never()).delete(anyLong(), anyLong());
        when(mapper.delete(3, 7)).thenReturn(1);
        service.delete(owner, 3);
        verify(mapper).delete(3, 7);
    }

    @Test
    void rejectsInvalidCoordinatesAndMissingPlace() {
        assertThat(assertThrows(ResponseStatusException.class, () -> service.create(owner,
                new HotplaceDto.Input("BUSAN", "장소", null, "MEDICAL", 95.0, 129.1, null))).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        verify(mapper, never()).insert(anyLong(), anyString(), anyString(), anyString(), anyString(),
                anyDouble(), anyDouble(), anyString());
        assertThat(assertThrows(ResponseStatusException.class, () -> service.find(99)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}
