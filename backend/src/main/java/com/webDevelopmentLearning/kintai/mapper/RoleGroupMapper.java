package com.webDevelopmentLearning.kintai.mapper;

import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RoleGroupMapper {

    List<RoleGroup> findAll();

    RoleGroup findById(@Param("id") Long id);

    RoleGroup findByCode(@Param("code") String code);

    RoleGroup findByName(@Param("name") String name);

    int countUsersByRoleGroupId(@Param("roleGroupId") Long roleGroupId);

    int insert(RoleGroup roleGroup);

    int update(RoleGroup roleGroup);

    int deleteById(@Param("id") Long id);
}
