package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.mapper.AttendanceMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 勤怠データの登録・更新サービス（id + updated_at による楽観的排他制御付き）
 */
@Service
@Transactional
public class AttendanceSaveService {

    private final AttendanceMapper attendanceMapper;

    public AttendanceSaveService(AttendanceMapper attendanceMapper) {
        this.attendanceMapper = attendanceMapper;
    }

    public AttendanceRecord create(AttendanceRecord record) {
        normalizeDefaults(record);
        if (attendanceMapper.findByWorkDate(record.getWorkDate()) != null) {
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
}
