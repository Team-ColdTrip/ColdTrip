package com.ssafy.coldtrip.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.community.dto.NoticeDto;
import com.ssafy.coldtrip.community.mapper.NoticeMapper;
import com.ssafy.coldtrip.community.service.NoticeService;
import java.security.Principal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class NoticeServiceTest {
    private final NoticeMapper mapper = mock(NoticeMapper.class);
    private final NoticeService service = new NoticeService(mapper);
    private final Principal owner = () -> "7";
    private final NoticeDto.Notice notice = new NoticeDto.Notice(9, 7L, "여행자", "제목", "내용", LocalDateTime.now(), LocalDateTime.now());

    @Test
    void createsAndChangesOnlyOwnedNotice() {
        when(mapper.lastId()).thenReturn(9L);
        when(mapper.find(9)).thenReturn(notice);
        when(mapper.update(9, 7, "새 제목", "새 내용")).thenReturn(1);
        when(mapper.delete(9, 7)).thenReturn(1);
        assertThat(service.create(owner, new NoticeDto.Input(" 제목 ", " 내용 "))).isEqualTo(notice);
        verify(mapper).insert(7, "제목", "내용");
        assertThat(service.update(owner, 9, new NoticeDto.Input(" 새 제목 ", " 새 내용 "))).isEqualTo(notice);
        service.delete(owner, 9);
        verify(mapper).delete(9, 7);
    }
    @Test
    void rejectsUnauthorizedAndOtherMembersChanges() {
        when(mapper.find(9)).thenReturn(notice);
        assertThat(assertThrows(ResponseStatusException.class, () -> service.create(null, new NoticeDto.Input("제목", "내용"))).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(assertThrows(ResponseStatusException.class, () -> service.update(() -> "8", 9, new NoticeDto.Input("제목", "내용"))).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(assertThrows(ResponseStatusException.class, () -> service.delete(() -> "8", 9)).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(mapper, never()).update(anyLong(), anyLong(), anyString(), anyString());
        verify(mapper, never()).delete(anyLong(), anyLong());
    }
    @Test
    void validatesInputAndMissingNotice() {
        for (NoticeDto.Input input : new NoticeDto.Input[] { new NoticeDto.Input(" ", "내용"), new NoticeDto.Input("제목", " "), new NoticeDto.Input("a".repeat(181), "내용"), new NoticeDto.Input("제목", "a".repeat(10001)) }) {
            assertThat(assertThrows(ResponseStatusException.class, () -> service.create(owner, input)).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
        assertThat(assertThrows(ResponseStatusException.class, () -> service.find(99)).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(mapper, never()).insert(anyLong(), anyString(), anyString());
    }
}
