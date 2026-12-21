package com.ssafy.coldtrip.community.mapper;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReviewMapper {
    Long spotId(@Param("placeId") String placeId);
    List<ReviewDto.Review> list(@Param("placeId") String placeId);
    List<ReviewDto.Summary> summaries();
    void insert(@Param("spotId") long spotId, @Param("memberId") long memberId,
                @Param("content") String content);
    long lastId();
    ReviewDto.Review find(@Param("id") long id);
    int update(@Param("id") long id, @Param("memberId") long memberId, @Param("content") String content);
    int delete(@Param("id") long id, @Param("memberId") long memberId);
}
