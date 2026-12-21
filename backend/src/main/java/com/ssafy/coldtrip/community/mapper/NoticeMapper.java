package com.ssafy.coldtrip.community.mapper;

import com.ssafy.coldtrip.community.dto.NoticeDto;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface NoticeMapper {
    List<NoticeDto.Notice> list();
    NoticeDto.Notice find(@Param("id") long id);
    void insert(@Param("authorId") long authorId, @Param("title") String title, @Param("content") String content);
    long lastId();
    int update(@Param("id") long id, @Param("authorId") long authorId,
               @Param("title") String title, @Param("content") String content);
    int delete(@Param("id") long id, @Param("authorId") long authorId);
}
