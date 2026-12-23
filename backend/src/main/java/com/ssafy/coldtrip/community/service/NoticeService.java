package com.ssafy.coldtrip.community.service;

import com.ssafy.coldtrip.community.dto.NoticeDto;
import com.ssafy.coldtrip.community.mapper.NoticeMapper;
import com.ssafy.coldtrip.user.domain.User;
import com.ssafy.coldtrip.user.mapper.UserMapper;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NoticeService {
    private final NoticeMapper mapper;
    private final UserMapper users;

    public NoticeService(NoticeMapper mapper, UserMapper users) {
        this.mapper = mapper;
        this.users = users;
    }

    public List<NoticeDto.Notice> list() {
        return mapper.list();
    }

    public NoticeDto.Notice find(long id) {
        NoticeDto.Notice notice = mapper.find(id);
        if (notice == null) throw missing();
        return notice;
    }

    @Transactional
    public NoticeDto.Notice create(Principal user, NoticeDto.Input body) {
        long author = admin(user);
        validate(body);
        mapper.insert(author, body.title().strip(), body.content().strip());
        return find(mapper.lastId());
    }

    @Transactional
    public NoticeDto.Notice update(Principal user, long id, NoticeDto.Input body) {
        admin(user);
        find(id);
        validate(body);
        if (mapper.update(id, body.title().strip(), body.content().strip()) != 1) throw missing();
        return find(id);
    }

    @Transactional
    public void delete(Principal user, long id) {
        admin(user);
        find(id);
        if (mapper.delete(id) != 1) throw missing();
    }

    private long admin(Principal user) {
        long id = owner(user);
        User member = users.findById(id);
        if (member == null || !"ADMIN".equalsIgnoreCase(member.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "관리자만 공지를 변경할 수 있어요.");
        }
        return id;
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
                || body.content() == null || body.content().isBlank() || body.content().length() > 10000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "제목(1~180자)과 내용(1~10,000자)을 확인해 주세요.");
        }
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "공지를 찾을 수 없어요.");
    }
}
