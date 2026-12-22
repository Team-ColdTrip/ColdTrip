package com.ssafy.coldtrip.community.mapper;

import com.ssafy.coldtrip.community.dto.HotplaceDto;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface HotplaceMapper {
    List<HotplaceDto.Hotplace> list(@Param("city") String city, @Param("category") String category);
    HotplaceDto.Hotplace find(@Param("id") long id);
    void insert(@Param("memberId") long memberId, @Param("cityCode") String cityCode,
                @Param("title") String title, @Param("description") String description,
                @Param("category") String category, @Param("lat") double lat, @Param("lng") double lng,
                @Param("imageUrl") String imageUrl);
    long lastId();
    int update(@Param("id") long id, @Param("memberId") long memberId, @Param("cityCode") String cityCode,
               @Param("title") String title, @Param("description") String description,
               @Param("category") String category, @Param("lat") double lat, @Param("lng") double lng,
               @Param("imageUrl") String imageUrl);
    int delete(@Param("id") long id, @Param("memberId") long memberId);
}
