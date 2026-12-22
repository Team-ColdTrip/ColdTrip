package com.ssafy.coldtrip.place.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PlaceMapper {
    PlaceRow findByPlaceKey(@Param("placeKey") String placeKey);

    void upsert(@Param("source") String source, @Param("sourceId") String sourceId,
                @Param("cityCode") String cityCode, @Param("title") String title,
                @Param("placeType") String placeType, @Param("category") String category,
                @Param("lat") double lat, @Param("lng") double lng,
                @Param("address") String address, @Param("imageUrl") String imageUrl);

    Long lastId();

    record PlaceRow(long id, String source, String sourceId, String cityCode, String title,
                    String placeType, String category, double lat, double lng,
                    String address, String imageUrl) {
    }
}
