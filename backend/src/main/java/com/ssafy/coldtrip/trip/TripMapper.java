package com.ssafy.coldtrip.trip;

import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 저장 일정과 MySQL의 {@code saved_trip} 테이블을 연결한다.
 * 회원 번호로 소유자를 제한하므로 다른 회원의 일정은 조회하거나 변경할 수 없다.
 */
@Mapper
public interface TripMapper {

    String SNAPSHOT_COLUMNS = "id, title, input_snapshot AS inputJson, result_snapshot AS resultJson, "
            + "version, created_at AS createdAt";

    /** 인증된 회원 번호가 실제 회원인지 확인한다. 소셜 회원은 이메일이 없을 수 있다. */
    @Select("SELECT id FROM member WHERE id = #{id}")
    Long findMemberIdById(@Param("id") long id);

    /** 판정을 마친 요청과 결과를 버전 0의 새 스냅샷으로 저장한다. */
    @Insert("""
            INSERT INTO saved_trip (member_id, title, input_snapshot, result_snapshot)
            VALUES (#{owner}, #{title}, #{inputJson}, #{resultJson})
            """)
    void insert(@Param("owner") long owner, @Param("title") String title,
                @Param("inputJson") String inputJson, @Param("resultJson") String resultJson);

    /** 같은 DB 연결에서 방금 저장한 일정의 번호를 읽는다. 서비스 트랜잭션 안에서 호출한다. */
    @Select("SELECT LAST_INSERT_ID()")
    long lastId();

    /** 내 일정을 최근에 저장한 순서로 조회한다. */
    @Select("SELECT id, title, version, created_at AS createdAt FROM saved_trip "
            + "WHERE member_id = #{owner} ORDER BY created_at DESC, id DESC")
    List<TripDto.Summary> list(@Param("owner") long owner);

    /** 소유한 일정 하나의 저장 원본과 결과를 조회한다. */
    @Select("SELECT " + SNAPSHOT_COLUMNS + " FROM saved_trip "
            + "WHERE member_id = #{owner} AND id = #{id}")
    TripSnapshot find(@Param("owner") long owner, @Param("id") long id);

    /** 예상 버전과 일치할 때만 제목을 바꾸고 버전을 하나 올린다. 변경 행 수를 돌려준다. */
    @Update("""
            UPDATE saved_trip
            SET title = #{title}, version = version + 1
            WHERE member_id = #{owner} AND id = #{id} AND version = #{version}
            """)
    int rename(@Param("owner") long owner, @Param("id") long id,
               @Param("version") int version, @Param("title") String title);

    /** 예상 버전과 일치할 때만 제목과 동선, 재계산한 스냅샷을 함께 바꾸고 버전을 올린다. */
    @Update("""
            UPDATE saved_trip
            SET title = #{title}, input_snapshot = #{inputJson}, result_snapshot = #{resultJson},
                version = version + 1
            WHERE member_id = #{owner} AND id = #{id} AND version = #{version}
            """)
    int update(@Param("owner") long owner, @Param("id") long id, @Param("version") int version,
               @Param("title") String title, @Param("inputJson") String inputJson,
               @Param("resultJson") String resultJson);

    /** 예상 버전과 일치할 때만 일정을 삭제한다. 삭제한 행 수를 돌려준다. */
    @Delete("""
            DELETE FROM saved_trip
            WHERE member_id = #{owner} AND id = #{id} AND version = #{version}
            """)
    int delete(@Param("owner") long owner, @Param("id") long id, @Param("version") int version);
}
