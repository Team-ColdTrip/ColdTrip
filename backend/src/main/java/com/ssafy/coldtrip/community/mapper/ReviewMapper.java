package com.ssafy.coldtrip.community.mapper;

import com.ssafy.coldtrip.community.dto.ReviewDto;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReviewMapper {
    String currentSummary(@Param("spotId") long spotId);
    List<ReviewDto.Pending> pendingSummaries();
    void saveSummary(@Param("spotId") long spotId, @Param("revision") String revision, @Param("summary") String summary);
    Long spotId(@Param("placeId") String placeId);
    List<ReviewDto.ReviewRow> list(@Param("placeId") String placeId);
    long count(@Param("spotId") long spotId);
    List<ReviewDto.ReviewRow> page(@Param("spotId") long spotId, @Param("limit") int limit,
                                   @Param("offset") long offset);
    List<ReviewDto.Summary> summaries();
    List<ReviewDto.PlaceSummary> placeSummaries();
    void insert(@Param("spotId") long spotId, @Param("memberId") long memberId,
                @Param("content") String content, @Param("tags") String tags,
                @Param("warning") boolean warning, @Param("classificationSource") String classificationSource);
    long lastId();
    ReviewDto.ReviewRow find(@Param("id") long id);
    int update(@Param("id") long id, @Param("memberId") long memberId, @Param("content") String content,
               @Param("tags") String tags, @Param("warning") boolean warning,
               @Param("classificationSource") String classificationSource);
    int delete(@Param("id") long id, @Param("memberId") long memberId);
    ReviewDto.Stats stats(@Param("spotId") long spotId);
    List<String> recentContents(@Param("spotId") long spotId, @Param("limit") int limit);
}
