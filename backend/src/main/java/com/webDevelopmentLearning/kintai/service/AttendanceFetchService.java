package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.mapper.AttendanceMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.List;

/**
 * 勤怠データの取得サービス
 */
@Service
@Transactional(readOnly = true)
public class AttendanceFetchService {

    private final AttendanceMapper attendanceMapper;

    public AttendanceFetchService(AttendanceMapper attendanceMapper) {
        this.attendanceMapper = attendanceMapper;
    }

    public List<AttendanceRecord> getMonthlyRecords(Long userId, int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        return attendanceMapper.findByDateRange(userId, ym.atDay(1), ym.atEndOfMonth());
    }

    public AttendanceRecord getById(Long id) {
        return attendanceMapper.findById(id);
    }
}
