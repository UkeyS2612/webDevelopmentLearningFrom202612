package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.mapper.AttendanceMapper;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * 勤怠データの登録・更新サービス（id + updated_at による楽観的排他制御付き）
 */
@Service
@Transactional
public class AttendanceSaveService {

    private static final Set<String> VALID_ATTENDANCE_TYPES = Set.of(
            "通常勤務", "有給休暇", "午前半休", "午後半休", "休日出勤", "欠勤"
    );
    private static final Set<String> VALID_WORK_LOCATION_TYPES = Set.of(
            "出社", "在宅", "外出"
    );

    private final AttendanceMapper attendanceMapper;
    private final UserMapper userMapper;

    public AttendanceSaveService(AttendanceMapper attendanceMapper, UserMapper userMapper) {
        this.attendanceMapper = attendanceMapper;
        this.userMapper = userMapper;
    }

    public AttendanceRecord create(AttendanceRecord record) {
        normalizeDefaults(record);
        validate(record);
        if (attendanceMapper.findByWorkDate(record.getUserId(), record.getWorkDate()) != null) {
            throw new OptimisticLockConflictException(
                    "この日付のデータは既に登録されています。画面を再読み込みしてください。"
            );
        }
        attendanceMapper.insert(record);
        return attendanceMapper.findById(record.getId());
    }

    public AttendanceRecord update(Long id, AttendanceRecord record) {
        if (record.getUpdatedAt() == null) {
            throw new IllegalArgumentException("排他制御キー (updatedAt) が指定されていません。");
        }
        normalizeDefaults(record);
        validate(record);
        record.setId(id);

        int updatedRows = attendanceMapper.updateWithOptimisticLock(record);
        if (updatedRows == 0) {
            throw new OptimisticLockConflictException(
                    "他の操作によりデータが更新または削除されています。最新データを再取得してください。"
            );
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
            throw new IllegalArgumentException("ユーザーは必須です。");
        }
        if (userMapper.findById(record.getUserId()) == null) {
            throw new IllegalArgumentException("指定されたユーザーが存在しません。");
        }
        if (record.getWorkDate() == null) {
            throw new IllegalArgumentException("勤務日は必須です。");
        }
        if (record.getAttendanceType() == null || !VALID_ATTENDANCE_TYPES.contains(record.getAttendanceType())) {
            throw new IllegalArgumentException("勤怠区分が不正です。");
        }
        if (record.getWorkLocationType() == null || !VALID_WORK_LOCATION_TYPES.contains(record.getWorkLocationType())) {
            throw new IllegalArgumentException("在宅区分が不正です。");
        }
        if (record.getBreakMinutes() < 0 || record.getLateNightBreakMinutes() < 0) {
            throw new IllegalArgumentException("休憩時間は 0 以上で指定してください。");
        }
        if (record.getEndDate().isBefore(record.getWorkDate())) {
            throw new IllegalArgumentException("終了日は勤務日以降の日付を指定してください。");
        }
        if (record.getStartTime() != null && record.getEndTime() != null) {
            LocalDateTime start = LocalDateTime.of(record.getWorkDate(), record.getStartTime());
            LocalDateTime end = LocalDateTime.of(record.getEndDate(), record.getEndTime());
            if (end.isBefore(start)) {
                throw new IllegalArgumentException("終了時刻は開始時刻以降を指定してください。");
            }
        }
    }
}
