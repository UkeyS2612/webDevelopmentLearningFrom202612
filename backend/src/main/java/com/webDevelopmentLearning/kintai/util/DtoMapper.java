package com.webDevelopmentLearning.kintai.util;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.generated.model.AttendanceCreateRequest;
import com.webDevelopmentLearning.kintai.generated.model.AttendanceResponse;
import com.webDevelopmentLearning.kintai.generated.model.AttendanceUpdateRequest;
import com.webDevelopmentLearning.kintai.generated.model.RoleGroupResponse;
import com.webDevelopmentLearning.kintai.generated.model.UserResponse;

import java.time.LocalTime;
import java.util.List;

/**
 * DB エンティティ（MyBatis 用）と OpenAPI 自動生成のリクエスト／レスポンス DTO を相互変換するユーティリティ。
 * DB のテーブル構造や機密フィールドを隠蔽し、API の入出力仕様との分離を保つために使用する。
 */
public final class DtoMapper {

    private DtoMapper() {
    }

    // =========================================================================
    // 社員（Entity -> Response）
    // =========================================================================

    /** 社員エンティティを API レスポンス用の {@link UserResponse} へ整形する */
    public static UserResponse toUserResponse(User user) {
        if (user == null) return null;
        return new UserResponse()
                .id(user.getId())
                .name(user.getName())
                .nameKana(user.getNameKana())
                .loginId(user.getLoginId())
                .roleGroupId(user.getRoleGroupId())
                .roleGroupCode(user.getRoleGroupCode())
                .roleGroupName(user.getRoleGroupName())
                .canViewAll(user.getCanViewAll())
                .createdAt(user.getCreatedAt());
    }

    /** 社員エンティティのリストを {@link UserResponse} リストへ整形する */
    public static List<UserResponse> toUserResponseList(List<User> users) {
        return users.stream().map(DtoMapper::toUserResponse).toList();
    }

    // =========================================================================
    // 権限グループ（Entity -> Response）
    // =========================================================================

    /** 権限グループエンティティを API レスポンス用の {@link RoleGroupResponse} へ整形する */
    public static RoleGroupResponse toRoleGroupResponse(RoleGroup rg) {
        if (rg == null) return null;
        return new RoleGroupResponse()
                .id(rg.getId())
                .code(rg.getCode())
                .name(rg.getName())
                .canViewAll(rg.getCanViewAll())
                .createdAt(rg.getCreatedAt());
    }

    /** 権限グループエンティティのリストを {@link RoleGroupResponse} リストへ整形する */
    public static List<RoleGroupResponse> toRoleGroupResponseList(List<RoleGroup> list) {
        return list.stream().map(DtoMapper::toRoleGroupResponse).toList();
    }

    // =========================================================================
    // 勤怠（Request -> Entity / Entity -> Response）
    // =========================================================================

    /** 勤怠エンティティを API レスポンス用の {@link AttendanceResponse} へ整形する */
    public static AttendanceResponse toAttendanceResponse(AttendanceRecord rec) {
        if (rec == null) return null;
        return new AttendanceResponse()
                .id(rec.getId())
                .userId(rec.getUserId())
                .workDate(rec.getWorkDate())
                .startTime(rec.getStartTime() != null ? rec.getStartTime().toString() : null)
                .endTime(rec.getEndTime() != null ? rec.getEndTime().toString() : null)
                .endDate(rec.getEndDate())
                .breakMinutes(rec.getBreakMinutes())
                .lateNightBreakMinutes(rec.getLateNightBreakMinutes())
                .attendanceType(rec.getAttendanceType())
                .workLocationType(rec.getWorkLocationType())
                .remarks(rec.getRemarks())
                .createdAt(rec.getCreatedAt())
                .updatedAt(rec.getUpdatedAt());
    }

    /** 勤怠エンティティのリストを {@link AttendanceResponse} リストへ整形する */
    public static List<AttendanceResponse> toAttendanceResponseList(List<AttendanceRecord> list) {
        return list.stream().map(DtoMapper::toAttendanceResponse).toList();
    }

    /** 勤怠登録リクエスト（{@link AttendanceCreateRequest}）を DB 保存用エンティティへ変換する */
    public static AttendanceRecord toAttendanceEntity(AttendanceCreateRequest req) {
        if (req == null) return null;
        AttendanceRecord rec = new AttendanceRecord();
        rec.setUserId(req.getUserId());
        rec.setWorkDate(req.getWorkDate());
        rec.setStartTime(parseLocalTime(req.getStartTime()));
        rec.setEndTime(parseLocalTime(req.getEndTime()));
        rec.setEndDate(req.getEndDate());
        rec.setBreakMinutes(req.getBreakMinutes());
        rec.setLateNightBreakMinutes(req.getLateNightBreakMinutes());
        rec.setAttendanceType(req.getAttendanceType());
        rec.setWorkLocationType(req.getWorkLocationType());
        rec.setRemarks(req.getRemarks());
        return rec;
    }

    /** 勤怠更新リクエスト（{@link AttendanceUpdateRequest}）を DB 保存用エンティティへ変換する */
    public static AttendanceRecord toAttendanceEntity(AttendanceUpdateRequest req) {
        if (req == null) return null;
        AttendanceRecord rec = new AttendanceRecord();
        rec.setUserId(req.getUserId());
        rec.setWorkDate(req.getWorkDate());
        rec.setStartTime(parseLocalTime(req.getStartTime()));
        rec.setEndTime(parseLocalTime(req.getEndTime()));
        rec.setEndDate(req.getEndDate());
        rec.setBreakMinutes(req.getBreakMinutes());
        rec.setLateNightBreakMinutes(req.getLateNightBreakMinutes());
        rec.setAttendanceType(req.getAttendanceType());
        rec.setWorkLocationType(req.getWorkLocationType());
        rec.setRemarks(req.getRemarks());
        rec.setUpdatedAt(req.getUpdatedAt());
        return rec;
    }

    private static LocalTime parseLocalTime(String value) {
        if (value == null || value.isBlank()) return null;
        return LocalTime.parse(value);
    }
}
