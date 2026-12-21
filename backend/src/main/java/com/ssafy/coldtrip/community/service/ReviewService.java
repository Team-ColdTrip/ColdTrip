package com.ssafy.coldtrip.community.service;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import com.ssafy.coldtrip.community.mapper.ReviewMapper;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReviewService {
    private final ReviewMapper mapper;

    public ReviewService(ReviewMapper mapper) { this.mapper = mapper; }

    public List<ReviewDto.Review> list(String placeId) {
        place(placeId);
        return mapper.list(placeId);
    }

    public List<ReviewDto.Summary> summaries() { return mapper.summaries(); }

    @Transactional
    public ReviewDto.Review create(Principal user, ReviewDto.Create body) {
        long memberId = owner(user);
        if (body == null) throw invalid();
        long spotId = place(body.placeId());
        mapper.insert(spotId, memberId, content(body.content()));
        return mapper.find(mapper.lastId());
    }

    @Transactional
    public ReviewDto.Review update(Principal user, long id, ReviewDto.Update body) {
        long memberId = owner(user);
        if (body == null) throw invalid();
        String text = content(body.content());
        owned(id, memberId);
        if (mapper.update(id, memberId, text) != 1) throw missing();
        return mapper.find(id);
    }

    @Transactional
    public void delete(Principal user, long id) {
        long memberId = owner(user);
        owned(id, memberId);
        if (mapper.delete(id, memberId) != 1) throw missing();
    }

    private long place(String placeId) {
        if (placeId == null || !placeId.matches("[a-z0-9-]{1,80}")) throw invalid();
        Long spotId = mapper.spotId(placeId);
        if (spotId == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "장소를 찾을 수 없어요.");
        return spotId;
    }

    private void owned(long id, long memberId) {
        ReviewDto.Review review = mapper.find(id);
        if (review == null) throw missing();
        if (review.memberId() != memberId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "본인이 작성한 후기만 변경할 수 있어요.");
        }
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
