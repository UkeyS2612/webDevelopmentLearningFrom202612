package com.webDevelopmentLearning.kintai.mapper;

import com.webDevelopmentLearning.kintai.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserMapper {

    List<User> findAll(@Param("cryptoKey") String cryptoKey);

    List<User> findByPrefixHmac(
            @Param("prefixHmac") String prefixHmac,
            @Param("cryptoKey") String cryptoKey
    );

    List<User> findPage(
            @Param("prefixHmac") String prefixHmac,
            @Param("limit") int limit,
            @Param("offset") int offset,
            @Param("cryptoKey") String cryptoKey
    );

    long countByPrefixHmac(@Param("prefixHmac") String prefixHmac);

    User findById(@Param("id") Long id, @Param("cryptoKey") String cryptoKey);

    User findByLoginId(@Param("loginId") String loginId, @Param("cryptoKey") String cryptoKey);

    User findByNameHmac(@Param("nameHmac") String nameHmac, @Param("cryptoKey") String cryptoKey);

    int countAll();

    int countAttendancesByUserId(@Param("userId") Long userId);

    int insert(@Param("user") User user, @Param("cryptoKey") String cryptoKey);

    int update(@Param("user") User user, @Param("cryptoKey") String cryptoKey);

    int deleteById(@Param("id") Long id);
}
