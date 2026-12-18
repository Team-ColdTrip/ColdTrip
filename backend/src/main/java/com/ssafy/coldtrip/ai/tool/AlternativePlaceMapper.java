package com.ssafy.coldtrip.ai.tool;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AlternativePlaceMapper {

    @Select("""
            SELECT id AS placeId, title, lat AS latitude, lng AS longitude
            FROM spot
            WHERE city_code = #{cityCode}
              AND category = 'INDOOR'
              AND place_type NOT IN ('AIRPORT', 'PICKUP')
            ORDER BY id
            """)
    List<SpotCandidate> findIndoorPlaces(@Param("cityCode") String cityCode);
}
