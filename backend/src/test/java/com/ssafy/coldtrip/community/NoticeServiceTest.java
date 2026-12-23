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
import com.ssafy.coldtrip.user.domain.User;
import com.ssafy.coldtrip.user.mapper.UserMapper;
import java.security.Principal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class NoticeServiceTest {
    private final NoticeMapper mapper = mock(NoticeMapper.class);
    private final UserMapper users = mock(UserMapper.class);
    private final NoticeService service = new NoticeService(mapper, users);
    private final Principal admin = () -> "7";
    private final NoticeDto.Notice notice = new NoticeDto.Notice(9, 7L, "관리자", "제목", "내용",
            LocalDateTime.now(), LocalDateTime.now());
    private final User adminUser = mock(User.class);
    private final User memberUser = mock(User.class);

    @BeforeEach
    void roles() {
        when(adminUser.getRole()).thenReturn("ADMIN");
        when(memberUser.getRole()).thenReturn("MEMBER");
    }

    @Test
    void adminCreatesAndChangesAnyNotice() {
        when(users.findById(7)).thenReturn(adminUser);
        when(mapper.lastId()).thenReturn(9L);
        when(mapper.find(9)).thenReturn(notice);
        when(mapper.update(9, "새 제목", "새 내용")).thenReturn(1);
        when(mapper.delete(9)).thenReturn(1);
        assertThat(service.create(admin, new NoticeDto.Input(" 제목 ", " 내용 "))).isEqualTo(notice);
        verify(mapper).insert(7, "제목", "내용");
        assertThat(service.update(admin, 9, new NoticeDto.Input(" 새 제목 ", " 새 내용 "))).isEqualTo(notice);
        service.delete(admin, 9);
        verify(mapper).delete(9);
    }

    @Test
    void memberAndAnonymousCannotChangeNotice() {
        when(users.findById(8)).thenReturn(memberUser);
        assertThat(assertThrows(ResponseStatusException.class,
                () -> service.create(() -> "8", new NoticeDto.Input("제목", "내용"))).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(assertThrows(ResponseStatusException.class,
                () -> service.delete(null, 9)).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(mapper, never()).insert(anyLong(), anyString(), anyString());
    }

    @Test
    void validatesInputAndMissingNotice() {
        when(users.findById(7)).thenReturn(adminUser);
        for (NoticeDto.Input input : new NoticeDto.Input[] {
                new NoticeDto.Input(" ", "내용"), new NoticeDto.Input("제목", " "),
                new NoticeDto.Input("a".repeat(181), "내용"), new NoticeDto.Input("제목", "a".repeat(10001))}) {
            assertThat(assertThrows(ResponseStatusException.class,
                    () -> service.create(admin, input)).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
        assertThat(assertThrows(ResponseStatusException.class, () -> service.find(99)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}
