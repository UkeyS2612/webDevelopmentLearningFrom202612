package com.webDevelopmentLearning.kintai.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 1日分の勤怠実績を表すエンティティ（{@code attendance_records} テーブルに対応）。
 */
@Data
public class AttendanceRecord {
    /** 勤怠レコードID（主キー） */
    private Long id;
    /** 対象社員ID（{@code users.id} への外部キー） */
    private Long userId;
    /** 勤務日（1社員1日1レコードのユニークキー構成要素） */
    private LocalDate workDate;
    /** 始業時刻 */
    private LocalTime startTime;
    /** 終業時刻 */
    private LocalTime endTime;
    /** 終了日付（翌日退勤の場合は {@code workDate} の翌日など） */
    private LocalDate endDate;
    /** 通常休憩時間（分） */
    private Integer breakMinutes;
    /** 深夜休憩時間（分） */
    private Integer lateNightBreakMinutes;
    /** 勤怠区分（通常勤務 / 有給休暇 / 午前半休 / 午後半休 / 休日出勤 / 欠勤） */
    private String attendanceType;
    /** 在宅区分（出社 / 在宅 / 外出） */
    private String workLocationType;
    /** 備考欄 */
    private String remarks;
    /** 作成日時 */
    private LocalDateTime createdAt;
    /** 更新日時（楽観的ロックの排他制御キーとして使用） */
    private LocalDateTime updatedAt;
}
