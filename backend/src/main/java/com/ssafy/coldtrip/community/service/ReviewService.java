package com.ssafy.coldtrip.community.service;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import com.ssafy.coldtrip.community.mapper.ReviewMapper;
import java.security.Principal;
import java.util.Arrays;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReviewService {
    private static final int PAGE_SIZE = 10;
    private final ReviewMapper mapper;
    private final ReviewClassificationService classification;

    public ReviewService(ReviewMapper mapper, ReviewClassificationService classification) {
        this.mapper = mapper;
        this.classification = classification;
    }

    public java.util.List<ReviewDto.Review> list(String placeId) {
        place(placeId);
        return mapper.list(placeId).stream().map(ReviewService::review).toList();
    }

    @Transactional(readOnly = true)
    public ReviewDto.Page page(String placeId, int page) {
        if (page < 1) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "후기 페이지 번호를 확인해 주세요.");
        long spotId = place(placeId);
        long total = mapper.count(spotId);
        int lastPage = (int) Math.min(Integer.MAX_VALUE, Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE));
        int currentPage = Math.min(page, lastPage);
        var items = mapper.page(spotId, PAGE_SIZE, (currentPage - 1L) * PAGE_SIZE)
                .stream().map(ReviewService::review).toList();
        return new ReviewDto.Page(items, total, currentPage, PAGE_SIZE, mapper.currentSummary(spotId));
    }

    public java.util.List<ReviewDto.Summary> summaries() {
        return mapper.summaries();
    }

    public java.util.List<ReviewDto.PlaceSummary> places() {
        return mapper.placeSummaries();
    }

    @Transactional
    public ReviewDto.Review create(Principal user, ReviewDto.Create body) {
        long memberId = owner(user);
        if (body == null) throw invalid();
        long spotId = place(body.placeId());
        String text = content(body.content());
        ReviewDto.Classification result = classification.classify(text);
        mapper.insert(spotId, memberId, text, String.join(",", result.tags()), result.warning(), result.source());
        return review(mapper.find(mapper.lastId()));
    }

    @Transactional
    public ReviewDto.Review update(Principal user, long id, ReviewDto.Update body) {
        long memberId = owner(user);
        if (body == null) throw invalid();
        String text = content(body.content());
        owned(id, memberId);
        ReviewDto.Classification result = classification.classify(text);
        if (mapper.update(id, memberId, text, String.join(",", result.tags()), result.warning(), result.source()) != 1) {
            throw missing();
        }
        return review(mapper.find(id));
    }

    @Transactional
    public void delete(Principal user, long id) {
        long memberId = owner(user);
        owned(id, memberId);
        if (mapper.delete(id, memberId) != 1) throw missing();
    }

    private long place(String placeId) {
        if (placeId == null || !placeId.matches("[A-Za-z0-9:_-]{1,160}")) throw invalid();
        Long spotId = mapper.spotId(placeId);
        if (spotId == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "장소를 찾을 수 없어요.");
        return spotId;
    }

    private void owned(long id, long memberId) {
        ReviewDto.ReviewRow review = mapper.find(id);
        if (review == null) throw missing();
        if (review.memberId() != memberId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "본인이 작성한 후기만 변경할 수 있어요.");
        }
    }

    private static ReviewDto.Review review(ReviewDto.ReviewRow row) {
        if (row == null) throw missing();
        java.util.List<String> tags = row.tags() == null || row.tags().isBlank()
                ? java.util.List.of()
                : Arrays.stream(row.tags().split(",")).map(String::strip).filter(value -> !value.isEmpty()).toList();
        return new ReviewDto.Review(row.id(), row.placeId(), row.memberId(), row.nickname(), row.content(),
                tags, row.warning(), row.classificationSource(), row.createdAt(), row.updatedAt());
    }

    private static long owner(Principal user) {
        try {
            long id = user == null ? 0 : Long.parseLong(user.getName());
            if (id > 0) return id;
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요해요.");
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요해요.");
    }

    private static String content(String content) {
        if (content == null || content.isBlank() || content.length() > 2000) throw invalid();
        return content.strip();
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "장소와 후기 내용(1~2,000자)을 확인해 주세요.");
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "후기를 찾을 수 없어요.");
    }
}
