package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.mapper.AttendanceMapper;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * 勤怠データの登録・更新サービス（id + updated_at による楽観的排他制御付き）
 */
@Service
@Transactional
@RequiredArgsConstructor
public class AttendanceSaveService {

    private static final Set<String> VALID_ATTENDANCE_TYPES = Set.of(
            "通常勤務", "有給休暇", "午前半休", "午後半休", "休日出勤", "欠勤"
    );
    private static final Set<String> VALID_WORK_LOCATION_TYPES = Set.of(
            "出社", "在宅", "外出"
    );

    private final AttendanceMapper attendanceMapper;
    private final UserMapper userMapper;
    private final CryptoHelper cryptoHelper;

    public AttendanceRecord create(AttendanceRecord record) {
        normalizeDefaults(record);
        validate(record);
        if (attendanceMapper.findByWorkDate(record.getUserId(), record.getWorkDate()) != null) {
            throw new OptimisticLockConflictException(ErrorMessages.WORK_DATE_ALREADY_EXISTS);
        }
        attendanceMapper.insert(record);
        return attendanceMapper.findById(record.getId());
    }

    public AttendanceRecord update(Long id, AttendanceRecord record) {
        if (record.getUpdatedAt() == null) {
            throw new IllegalArgumentException(ErrorMessages.OPTIMISTIC_LOCK_KEY_MISSING);
        }
        normalizeDefaults(record);
        validate(record);
        record.setId(id);

        int updatedRows = attendanceMapper.updateWithOptimisticLock(record);
        if (updatedRows == 0) {
            throw new OptimisticLockConflictException(ErrorMessages.OPTIMISTIC_LOCK_CONFLICT);
        }
        return attendanceMapper.findById(id);
    }

    public void delete(Long id) {
        attendanceMapper.deleteById(id);
    }

    private void normalizeDefaults(AttendanceRecord record) {
        if (record.getBreakMinutes() == null) {
            record.setBreakMinutes(0);
        }
        if (record.getLateNightBreakMinutes() == null) {
            record.setLateNightBreakMinutes(0);
        }
        if (record.getEndDate() == null) {
            record.setEndDate(record.getWorkDate());
        }
    }

    private void validate(AttendanceRecord record) {
        if (record.getUserId() == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_REQUIRED);
        }
        if (userMapper.findById(record.getUserId(), cryptoHelper.getCryptoKey()) == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_NOT_FOUND);
        }
        if (record.getWorkDate() == null) {
            throw new IllegalArgumentException(ErrorMessages.WORK_DATE_REQUIRED);
        }
        if (record.getAttendanceType() == null || !VALID_ATTENDANCE_TYPES.contains(record.getAttendanceType())) {
            throw new IllegalArgumentException(ErrorMessages.INVALID_ATTENDANCE_TYPE);
        }
        if (record.getWorkLocationType() == null || !VALID_WORK_LOCATION_TYPES.contains(record.getWorkLocationType())) {
            throw new IllegalArgumentException(ErrorMessages.INVALID_WORK_LOCATION_TYPE);
        }
        if (record.getBreakMinutes() < 0 || record.getLateNightBreakMinutes() < 0) {
            throw new IllegalArgumentException(ErrorMessages.NEGATIVE_BREAK_MINUTES);
        }
        if (record.getEndDate().isBefore(record.getWorkDate())) {
            throw new IllegalArgumentException(ErrorMessages.END_DATE_BEFORE_WORK_DATE);
        }
        if (record.getStartTime() != null && record.getEndTime() != null) {
            LocalDateTime start = LocalDateTime.of(record.getWorkDate(), record.getStartTime());
            LocalDateTime end = LocalDateTime.of(record.getEndDate(), record.getEndTime());
            if (end.isBefore(start)) {
                throw new IllegalArgumentException(ErrorMessages.END_TIME_BEFORE_START_TIME);
            }
        }
    }
}
