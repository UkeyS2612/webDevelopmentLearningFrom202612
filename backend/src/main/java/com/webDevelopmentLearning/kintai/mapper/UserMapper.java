package com.webDevelopmentLearning.kintai.mapper;

import com.webDevelopmentLearning.kintai.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserMapper {

    List<User> findAll();

    User findById(@Param("id") Long id);
}
