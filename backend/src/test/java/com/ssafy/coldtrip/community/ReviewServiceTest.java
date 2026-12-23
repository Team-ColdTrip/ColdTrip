package com.ssafy.coldtrip.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import com.ssafy.coldtrip.community.mapper.ReviewMapper;
import com.ssafy.coldtrip.community.service.DisabledReviewTagClassifier;
import com.ssafy.coldtrip.community.service.ReviewClassificationService;
import com.ssafy.coldtrip.community.service.ReviewService;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ReviewServiceTest {
    private final ReviewMapper mapper = mock(ReviewMapper.class);
    private final ReviewService service = new ReviewService(mapper,
            new ReviewClassificationService(new DisabledReviewTagClassifier()));
    private final Principal owner = () -> "7";
    private final ReviewDto.ReviewRow row = new ReviewDto.ReviewRow(9, "tyo-haneda", 7,
            "여행자", "보안검색에서 통과했어요", "보안검색", false, "RULE",
            LocalDateTime.now(), LocalDateTime.now());
    private final ReviewDto.Review expected = new ReviewDto.Review(9, "tyo-haneda", 7,
            "여행자", "보안검색에서 통과했어요", List.of("보안검색"), false, "RULE",
            row.createdAt(), row.updatedAt());

    @Test
    void savesTrimmedTextAndClassifiesTags() {
        when(mapper.spotId("tyo-haneda")).thenReturn(4L);
        when(mapper.lastId()).thenReturn(9L);
        when(mapper.find(9)).thenReturn(row);
        assertThat(service.create(owner, new ReviewDto.Create("tyo-haneda", "  보안검색에서 통과했어요  ")))
                .isEqualTo(expected);
        verify(mapper).insert(4L, 7L, "보안검색에서 통과했어요", "보안검색", false, "RULE");
    }

    @Test
    void publiclyReadsReviewsAndRejectsUnknownPlaces() {
        when(mapper.spotId("missing")).thenReturn(null);
        when(mapper.spotId("tyo-haneda")).thenReturn(4L);
        when(mapper.list("tyo-haneda")).thenReturn(List.of(row));
        assertThat(service.list("tyo-haneda")).containsExactly(expected);
        assertThat(assertThrows(ResponseStatusException.class, () -> service.list("missing")).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void loadsTenReviewsPerPageAndClampsPageAfterDeletion() {
        when(mapper.spotId("tyo-haneda")).thenReturn(4L);
        when(mapper.count(4L)).thenReturn(11L);
        when(mapper.page(4L, 10, 10L)).thenReturn(List.of(row));

        assertThat(service.page("tyo-haneda", 3))
                .isEqualTo(new ReviewDto.Page(List.of(expected), 11, 2, 10, null));
    }

    @Test
    void rejectsBlankOversizedAndMissingContent() {
        when(mapper.spotId("tyo-haneda")).thenReturn(4L);
        for (String content : new String[] {null, " \n ", "a".repeat(2001)}) {
            assertThat(assertThrows(ResponseStatusException.class,
                    () -> service.create(owner, new ReviewDto.Create("tyo-haneda", content))).getStatusCode())
                    .isEqualTo(HttpStatus.BAD_REQUEST);
        }
        verify(mapper, never()).insert(anyLong(), anyLong(), anyString(), anyString(), anyBoolean(), anyString());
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
        when(mapper.find(9)).thenReturn(row);
        Principal other = () -> "8";
        assertThat(assertThrows(ResponseStatusException.class,
                () -> service.update(other, 9, new ReviewDto.Update("다른 내용"))).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(assertThrows(ResponseStatusException.class, () -> service.delete(other, 9)).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        verify(mapper, never()).update(anyLong(), anyLong(), anyString(), anyString(), anyBoolean(), anyString());
        verify(mapper, never()).delete(anyLong(), anyLong());
    }

    @Test
    void updatesAndDeletesOnlyOwnedRows() {
        ReviewDto.ReviewRow updated = new ReviewDto.ReviewRow(9, "tyo-haneda", 7, "여행자",
                "수정 후기", "현장 후기", false, "RULE", row.createdAt(), row.updatedAt());
        when(mapper.find(9)).thenReturn(row, updated);
        when(mapper.update(9, 7, "수정 후기", "현장 후기", false, "RULE")).thenReturn(1);
        when(mapper.delete(9, 7)).thenReturn(1);
        assertThat(service.update(owner, 9, new ReviewDto.Update(" 수정 후기 ")).content()).isEqualTo("수정 후기");
        service.delete(owner, 9);
        verify(mapper).update(9, 7, "수정 후기", "현장 후기", false, "RULE");
        verify(mapper).delete(9, 7);
    }

    @Test
    void listsEverySharedPlaceWithReviewSummary() {
        ReviewDto.PlaceSummary shared = new ReviewDto.PlaceSummary(
                "GOOGLE_PLACES:abc", 21, "도쿄역", "TOKYO", "도쿄", "airport", false, 0, null, null);
        when(mapper.placeSummaries()).thenReturn(List.of(shared));
        assertThat(service.places()).containsExactly(shared);
    }

    @Test
    void missingReviewCannotBeChanged() {
        assertThat(assertThrowsMissing()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private HttpStatus assertThrowsMissing() {
        return HttpStatus.valueOf(assertThrows(ResponseStatusException.class,
                () -> service.delete(owner, 9)).getStatusCode().value());
    }
}
