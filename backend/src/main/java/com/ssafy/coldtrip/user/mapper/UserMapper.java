package com.ssafy.coldtrip.user.mapper;

import com.ssafy.coldtrip.user.domain.User;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserMapper {

    String USER_COLUMNS = """
            id, email, nickname AS name, auth_version AS authVersion, password_hash AS passwordHash, provider,
            provider_subject AS providerSubject, role, created_at AS createdAt, updated_at AS updatedAt
            """;

    @Insert("""
            INSERT INTO member (email, nickname, password_hash, provider, provider_subject)
            VALUES (#{email}, #{name}, #{passwordHash}, #{provider}, #{providerSubject})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insert(User user);

    @Select("SELECT " + USER_COLUMNS + " FROM member WHERE id = #{id}")
    User findById(@Param("id") long id);

    @Select("SELECT " + USER_COLUMNS + " FROM member WHERE email = #{email}")
    User findByEmail(@Param("email") String email);

    @Select("SELECT " + USER_COLUMNS + """
             FROM member WHERE provider = #{provider} AND provider_subject = #{subject}
            """)
    User findBySocialIdentity(@Param("provider") String provider, @Param("subject") String subject);

    @Select("SELECT EXISTS(SELECT 1 FROM member WHERE id = #{id} AND auth_version = #{version})")
    boolean isActive(@Param("id") long id, @Param("version") long version);

    @Update("""
            UPDATE member SET password_hash = #{passwordHash}, auth_version = auth_version + 1
            WHERE id = #{id} AND provider = 'email' AND auth_version = #{version}
            """)
    int changePassword(@Param("id") long id, @Param("version") long version,
            @Param("passwordHash") String passwordHash);

    @Update("UPDATE member SET nickname = #{name} WHERE id = #{id}")
    void updateName(@Param("id") long id, @Param("name") String name);

    @Delete("DELETE FROM member WHERE id = #{id}")
    int deleteById(@Param("id") long id);
}
