package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.mapper.AttendanceMapper;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

/**
 * 勤怠データの登録・更新サービス（id + updated_at による楽観的排他制御付き）
 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class AttendanceSaveService {

    private static final Set<String> VALID_ATTENDANCE_TYPES = Set.of(
            "通常勤務", "有給休暇", "午前半休", "午後半休", "休日出勤", "欠勤"
    );
    private static final Set<String> VALID_WORK_LOCATION_TYPES = Set.of(
            "出社", "在宅", "外出"
    );
    /** 在宅区分を不要（NULL）とする勤怠区分 */
    private static final Set<String> NO_LOCATION_ATTENDANCE_TYPES = Set.of(
            "有給休暇", "欠勤"
    );

    private final AttendanceMapper attendanceMapper;
    private final UserMapper userMapper;
    private final CryptoHelper cryptoHelper;

    /**
     * 勤怠レコードを新規登録し、登録後の対象月の勤怠一覧を返す。
     * 同一社員・同一勤務日のレコードが既に存在する場合は楽観的ロック競合例外を送出する。
     */
    public List<AttendanceRecord> create(AttendanceRecord record) {
        normalizeDefaults(record);
        validate(record);
        // 1社員1日1件制約の事前チェック（別タブ等での重複登録を 409 Conflict で通知）
        if (attendanceMapper.findByWorkDate(record.getUserId(), record.getWorkDate()) != null) {
            throw new OptimisticLockConflictException(ErrorMessages.WORK_DATE_ALREADY_EXISTS);
        }
        try {
            attendanceMapper.insert(record);
        } catch (DuplicateKeyException ex) {
            throw new OptimisticLockConflictException(ErrorMessages.WORK_DATE_ALREADY_EXISTS);
        }
        return findMonthlyRecords(record.getUserId(), record.getWorkDate());
    }

    /**
     * 既存の勤怠レコードを楽観的ロック付きで更新し、更新後の対象月の勤怠一覧を返す。
     * {@code updatedAt} が DB と一致しない場合（他画面等で更新・削除済み）は 409 例外を送出する。
     */
    public List<AttendanceRecord> update(Long id, AttendanceRecord record) {
        if (record.getUpdatedAt() == null) {
            throw new IllegalArgumentException(ErrorMessages.OPTIMISTIC_LOCK_KEY_MISSING);
        }
        normalizeDefaults(record);
        validate(record);
        record.setId(id);

        // id / userId / updatedAt が一致する場合のみ更新（0件なら競合）
        int updatedRows = attendanceMapper.updateWithOptimisticLock(record);
        if (updatedRows == 0) {
            throw new OptimisticLockConflictException(ErrorMessages.OPTIMISTIC_LOCK_CONFLICT);
        }
        return findMonthlyRecords(record.getUserId(), record.getWorkDate());
    }

    /**
     * 指定IDの勤怠レコードを削除し、削除後の対象月の勤怠一覧を返す。
     * 既に削除済みでレコードが存在しない場合は楽観的ロック競合例外（409）を送出する。
     */
    public List<AttendanceRecord> delete(Long id) {
        AttendanceRecord existing = attendanceMapper.findById(id);
        if (existing == null) {
            throw new OptimisticLockConflictException(ErrorMessages.OPTIMISTIC_LOCK_CONFLICT);
        }
        attendanceMapper.deleteById(id);
        return findMonthlyRecords(existing.getUserId(), existing.getWorkDate());
    }

    /**
     * 保存・削除後に画面へ返却する対象月の勤怠一覧を DB から取得する（サービス間通信を避け DAO を直接利用）。
     */
    private List<AttendanceRecord> findMonthlyRecords(Long userId, LocalDate workDate) {
        YearMonth ym = YearMonth.from(workDate);
        return attendanceMapper.findByDateRange(userId, ym.atDay(1), ym.atEndOfMonth());
    }

    /**
     * 未指定の数値項目を 0 に、未指定の終了日を勤務日と同日に補完する。
     * 有給休暇・欠勤の場合は在宅区分を常に null へ正規化する。
     */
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
        if (NO_LOCATION_ATTENDANCE_TYPES.contains(record.getAttendanceType())) {
            record.setWorkLocationType(null);
        }
    }

    /**
     * 勤怠レコードの必須項目・区分値・日時の整合性（日跨ぎ含む）を検証する。
     */
    private void validate(AttendanceRecord record) {
        if (record.getUserId() == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_REQUIRED);
        }
        // 対象社員が実在するか DB 確認
        if (userMapper.findById(record.getUserId(), cryptoHelper.getCryptoKey()) == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_NOT_FOUND);
        }
        if (record.getWorkDate() == null) {
            throw new IllegalArgumentException(ErrorMessages.WORK_DATE_REQUIRED);
        }
        if (record.getAttendanceType() == null || !VALID_ATTENDANCE_TYPES.contains(record.getAttendanceType())) {
            throw new IllegalArgumentException(ErrorMessages.INVALID_ATTENDANCE_TYPE);
        }
        if (!NO_LOCATION_ATTENDANCE_TYPES.contains(record.getAttendanceType())) {
            if (record.getWorkLocationType() == null || !VALID_WORK_LOCATION_TYPES.contains(record.getWorkLocationType())) {
                throw new IllegalArgumentException(ErrorMessages.INVALID_WORK_LOCATION_TYPE);
            }
        }
        if (record.getBreakMinutes() < 0 || record.getLateNightBreakMinutes() < 0) {
            throw new IllegalArgumentException(ErrorMessages.NEGATIVE_BREAK_MINUTES);
        }
        if (record.getEndDate().isBefore(record.getWorkDate())) {
            throw new IllegalArgumentException(ErrorMessages.END_DATE_BEFORE_WORK_DATE);
        }
        // 開始日時と終了日時（日付＋時刻）を組み合わせて逆転していないか検証（翌日退勤を許可）
        if (record.getStartTime() != null && record.getEndTime() != null) {
            LocalDateTime start = LocalDateTime.of(record.getWorkDate(), record.getStartTime());
            LocalDateTime end = LocalDateTime.of(record.getEndDate(), record.getEndTime());
            if (end.isBefore(start)) {
                throw new IllegalArgumentException(ErrorMessages.END_TIME_BEFORE_START_TIME);
            }
        }
    }
}
