package com.ssafy.coldtrip.news.mapper;

import java.time.LocalDateTime;
import java.util.List;

import com.ssafy.coldtrip.news.dto.NewsDto;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface NewsMapper {

    /** 같은 URL이면 제목·도시·매체·발행일을 갱신하고 수집 시각도 새로 기록한다. */
    @Insert("""
            INSERT INTO travel_news (city_code, title, url, source, published_at)
            VALUES (#{cityCode}, #{title}, #{url}, #{source}, #{publishedAt})
            ON DUPLICATE KEY UPDATE
                city_code = VALUES(city_code),
                title = VALUES(title),
                source = VALUES(source),
                published_at = VALUES(published_at),
                collected_at = CURRENT_TIMESTAMP(6)
            """)
    int upsert(@Param("cityCode") String cityCode, @Param("title") String title,
               @Param("url") String url, @Param("source") String source,
               @Param("publishedAt") LocalDateTime publishedAt);

    /** 도시 지정 뉴스와 공통 뉴스를 최신 발행 순서로 조회한다. */
    @Select("""
            SELECT id, city_code AS cityCode, title, url, source,
                   published_at AS publishedAt, collected_at AS collectedAt
            FROM travel_news
            WHERE #{cityCode} IS NULL OR city_code = #{cityCode} OR city_code IS NULL
            ORDER BY published_at DESC, id DESC
            LIMIT #{limit}
            """)
    List<NewsDto.Item> findLatest(@Param("cityCode") String cityCode, @Param("limit") int limit);

    /** 재기동·색인 재시도 때 DB에 남은 원문 전체를 복원한다. */
    @Select("""
            SELECT id, city_code AS cityCode, title, url, source,
                   published_at AS publishedAt, collected_at AS collectedAt
            FROM travel_news
            ORDER BY id
            """)
    List<NewsDto.Item> findAllForIndex();

    @Select("SELECT COUNT(*) FROM travel_news")
    long count();
}
