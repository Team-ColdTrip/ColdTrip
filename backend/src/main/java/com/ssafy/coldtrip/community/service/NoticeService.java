package com.ssafy.coldtrip.community.service;

import com.ssafy.coldtrip.community.dto.NoticeDto;
import com.ssafy.coldtrip.community.mapper.NoticeMapper;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NoticeService {
    private final NoticeMapper mapper;
    public NoticeService(NoticeMapper mapper) { this.mapper = mapper; }
    public List<NoticeDto.Notice> list() { return mapper.list(); }
    public NoticeDto.Notice find(long id) {
        NoticeDto.Notice notice = mapper.find(id);
        if (notice == null) throw missing();
        return notice;
    }
    @Transactional
    public NoticeDto.Notice create(Principal user, NoticeDto.Input body) {
        long author = owner(user);
        validate(body);
        mapper.insert(author, body.title().strip(), body.content().strip());
        return find(mapper.lastId());
    }
    @Transactional
    public NoticeDto.Notice update(Principal user, long id, NoticeDto.Input body) {
        long author = owner(user);
        validate(body);
        owned(id, author);
        if (mapper.update(id, author, body.title().strip(), body.content().strip()) != 1) throw missing();
        return find(id);
    }
    @Transactional
    public void delete(Principal user, long id) {
        long author = owner(user);
        owned(id, author);
        if (mapper.delete(id, author) != 1) throw missing();
    }
    private void owned(long id, long author) {
        Long authorId = find(id).authorId();
        if (authorId == null || authorId.longValue() != author)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "본인이 작성한 공지만 변경할 수 있어요.");
    }
    private static long owner(Principal user) {
        try {
            long id = user == null ? 0 : Long.parseLong(user.getName());
            if (id > 0) return id;
        } catch (NumberFormatException ignored) { /* Invalid principal is unauthenticated. */ }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요해요.");
    }
    private static void validate(NoticeDto.Input body) {
        if (body == null || body.title() == null || body.title().isBlank() || body.title().length() > 180
                || body.content() == null || body.content().isBlank() || body.content().length() > 10000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "제목(1~180자)과 내용(1~10,000자)을 확인해 주세요.");
    }
    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "공지를 찾을 수 없어요.");
    }
}
