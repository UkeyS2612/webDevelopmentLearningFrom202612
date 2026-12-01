package com.webDevelopmentLearning.kintai.mapper;

import com.webDevelopmentLearning.kintai.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserMapper {

    List<User> findAll();

    User findById(@Param("id") Long id);

    User findByLoginId(@Param("loginId") String loginId);

    User findByName(@Param("name") String name);

    int countAll();

    int countAttendancesByUserId(@Param("userId") Long userId);

    int insert(User user);

    int update(User user);

    int deleteById(@Param("id") Long id);
}
