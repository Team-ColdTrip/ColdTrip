package com.ssafy.coldtrip.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import com.ssafy.coldtrip.community.mapper.ReviewMapper;
import com.ssafy.coldtrip.community.service.ReviewService;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ReviewServiceTest {
    private final ReviewMapper mapper = mock(ReviewMapper.class);
    private final ReviewService service = new ReviewService(mapper);
    private final Principal owner = () -> "7";
    private final ReviewDto.Review review = new ReviewDto.Review(9, "tyo-haneda", 7,
            "여행자", "보냉백으로 통과했어요", LocalDateTime.now(), LocalDateTime.now());

    @Test
    void savesTrimmedTextAndReadsPersistedReview() {
        when(mapper.spotId("tyo-haneda")).thenReturn(4L);
        when(mapper.lastId()).thenReturn(9L);
        when(mapper.find(9)).thenReturn(review);
        assertThat(service.create(owner, new ReviewDto.Create("tyo-haneda", "  보냉백으로 통과했어요  ")))
                .isEqualTo(review);
        verify(mapper).insert(4L, 7L, "보냉백으로 통과했어요");
    }

    @Test
    void publiclyReadsReviewsAndRejectsUnknownPlaces() {
        when(mapper.spotId("missing")).thenReturn(null);
        when(mapper.spotId("tyo-haneda")).thenReturn(4L);
        when(mapper.list("tyo-haneda")).thenReturn(List.of(review));
        assertThat(service.list("tyo-haneda")).containsExactly(review);
        assertThat(assertThrows(ResponseStatusException.class, () -> service.list("missing")).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectsBlankOversizedAndMissingContent() {
        when(mapper.spotId("tyo-haneda")).thenReturn(4L);
        for (String content : new String[] {null, " \n ", "a".repeat(2001)}) {
            assertThat(assertThrows(ResponseStatusException.class,
                    () -> service.create(owner, new ReviewDto.Create("tyo-haneda", content))).getStatusCode())
                    .isEqualTo(HttpStatus.BAD_REQUEST);
        }
        verify(mapper, never()).insert(anyLong(), anyLong(), anyString());
    }

    @Test
    void rejectsUnauthenticatedWrites() {
        assertThat(assertThrows(ResponseStatusException.class,
                () -> service.create(null, new ReviewDto.Create("tyo-haneda", "내용"))).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(assertThrows(ResponseStatusException.class,
                () -> service.delete(() -> "invalid", 9)).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void rejectsOtherMembersUpdateAndDeleteBeforeMutation() {
        when(mapper.find(9)).thenReturn(review);
        Principal other = () -> "8";
        assertThat(assertThrows(ResponseStatusException.class,
                () -> service.update(other, 9, new ReviewDto.Update("다른 내용"))).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(assertThrows(ResponseStatusException.class, () -> service.delete(other, 9)).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        verify(mapper, never()).update(anyLong(), anyLong(), anyString());
        verify(mapper, never()).delete(anyLong(), anyLong());
    }

    @Test
    void updatesAndDeletesOnlyOwnedRows() {
        when(mapper.find(9)).thenReturn(review);
        when(mapper.update(9, 7, "수정 후기")).thenReturn(1);
        when(mapper.delete(9, 7)).thenReturn(1);
        assertThat(service.update(owner, 9, new ReviewDto.Update(" 수정 후기 "))).isEqualTo(review);
        service.delete(owner, 9);
        verify(mapper).update(9, 7, "수정 후기");
        verify(mapper).delete(9, 7);
    }

    @Test
    void missingReviewCannotBeChanged() {
        assertThat(assertThrows(ResponseStatusException.class, () -> service.delete(owner, 9)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}
