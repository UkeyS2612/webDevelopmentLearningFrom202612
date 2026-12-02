package com.webDevelopmentLearning.kintai.mapper;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * 勤怠実績テーブル（{@code attendance_records}）への DB アクセスを行う MyBatis Mapper。
 */
@Mapper
public interface AttendanceMapper {

    /**
     * 指定社員の期間内（{@code startDate} 〜 {@code endDate}）の勤怠一覧を勤務日昇順で取得する。
     */
    List<AttendanceRecord> findByDateRange(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    /**
     * 指定社員・指定勤務日の勤怠レコードを1件取得する（重複登録チェックなどに使用）。
     */
    AttendanceRecord findByWorkDate(
            @Param("userId") Long userId,
            @Param("workDate") LocalDate workDate
    );

    /**
     * 主キー（ID）で勤怠レコードを1件取得する。
     */
    AttendanceRecord findById(@Param("id") Long id);

    /**
     * 勤怠レコードを新規登録する（採番された ID は引数の {@code record.id} にセットされる）。
     */
    int insert(AttendanceRecord record);

    /**
     * 楽観的ロック付きで勤怠レコードを更新する。
     * 主キー（{@code id}）・社員ID（{@code userId}）・更新日時（{@code updatedAt}）がすべて一致する場合のみ更新する。
     *
     * @return 更新された行数（競合または対象なしの場合は 0）
     */
    int updateWithOptimisticLock(AttendanceRecord record);

    /**
     * 指定IDの勤怠レコードを削除する。
     */
    int deleteById(@Param("id") Long id);
}
