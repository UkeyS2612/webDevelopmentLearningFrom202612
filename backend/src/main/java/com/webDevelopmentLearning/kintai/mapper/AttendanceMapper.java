package com.webDevelopmentLearning.kintai.mapper;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface AttendanceMapper {

    List<AttendanceRecord> findByDateRange(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    AttendanceRecord findByWorkDate(
            @Param("userId") Long userId,
            @Param("workDate") LocalDate workDate
    );

    AttendanceRecord findById(@Param("id") Long id);

    int insert(AttendanceRecord record);

    /**
     * Updates a record only when both id and updatedAt match (optimistic locking).
     *
     * @return number of affected rows (0 if conflict or not found)
     */
    int updateWithOptimisticLock(AttendanceRecord record);

    int deleteById(@Param("id") Long id);
}
