package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.mapper.AttendanceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.List;

/**
 * 勤怠データの取得サービス
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AttendanceFetchService {

    private final AttendanceMapper attendanceMapper;

    /**
     * 指定社員・指定年月の勤怠レコード一覧を月初〜月末の範囲で取得する。
     *
     * @param userId 対象社員ID
     * @param year   対象年（西暦）
     * @param month  対象月（1〜12）
     * @return 勤務日昇順の勤怠レコードリスト
     */
    public List<AttendanceRecord> getMonthlyRecords(Long userId, int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        return attendanceMapper.findByDateRange(userId, ym.atDay(1), ym.atEndOfMonth());
    }

    /**
     * 主キー（ID）で勤怠レコードを1件取得する。
     */
    public AttendanceRecord getById(Long id) {
        return attendanceMapper.findById(id);
    }
}
