package com.webDevelopmentLearning.kintai.util;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.generated.model.AttendanceRecordDto;
import com.webDevelopmentLearning.kintai.generated.model.RoleGroupDto;
import com.webDevelopmentLearning.kintai.generated.model.UserDto;

import java.time.LocalTime;
import java.util.List;

/**
 * DB エンティティ（MyBatis 用）と OpenAPI 自動生成 DTO を相互変換するユーティリティ。
 * DB 側の暗号化カラムや機密フィールドを分離しつつ、API 仕様との型一致を保つために使用する。
 */
public final class DtoMapper {

    private DtoMapper() {
    }

    /** 社員エンティティを OpenAPI 生成の {@link UserDto} へ変換する */
    public static UserDto toUserDto(User user) {
        if (user == null) return null;
        return new UserDto()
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

    /** 社員エンティティのリストを {@link UserDto} リストへ変換する */
    public static List<UserDto> toUserDtoList(List<User> users) {
        return users.stream().map(DtoMapper::toUserDto).toList();
    }

    /** 権限グループエンティティを OpenAPI 生成の {@link RoleGroupDto} へ変換する */
    public static RoleGroupDto toRoleGroupDto(RoleGroup rg) {
        if (rg == null) return null;
        return new RoleGroupDto()
                .id(rg.getId())
                .code(rg.getCode())
                .name(rg.getName())
                .canViewAll(rg.getCanViewAll())
                .createdAt(rg.getCreatedAt());
    }

    /** 権限グループエンティティのリストを {@link RoleGroupDto} リストへ変換する */
    public static List<RoleGroupDto> toRoleGroupDtoList(List<RoleGroup> list) {
        return list.stream().map(DtoMapper::toRoleGroupDto).toList();
    }

    /** 勤怠エンティティを OpenAPI 生成の {@link AttendanceRecordDto} へ変換する */
    public static AttendanceRecordDto toAttendanceDto(AttendanceRecord rec) {
        if (rec == null) return null;
        return new AttendanceRecordDto()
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

    /** 勤怠エンティティのリストを {@link AttendanceRecordDto} リストへ変換する */
    public static List<AttendanceRecordDto> toAttendanceDtoList(List<AttendanceRecord> list) {
        return list.stream().map(DtoMapper::toAttendanceDto).toList();
    }

    /** OpenAPI 生成の {@link AttendanceRecordDto} を DB 保存用の {@link AttendanceRecord} エンティティへ変換する */
    public static AttendanceRecord toAttendanceEntity(AttendanceRecordDto dto) {
        if (dto == null) return null;
        AttendanceRecord rec = new AttendanceRecord();
        rec.setId(dto.getId());
        rec.setUserId(dto.getUserId());
        rec.setWorkDate(dto.getWorkDate());
        rec.setStartTime(parseLocalTime(dto.getStartTime()));
        rec.setEndTime(parseLocalTime(dto.getEndTime()));
        rec.setEndDate(dto.getEndDate());
        rec.setBreakMinutes(dto.getBreakMinutes());
        rec.setLateNightBreakMinutes(dto.getLateNightBreakMinutes());
        rec.setAttendanceType(dto.getAttendanceType());
        rec.setWorkLocationType(dto.getWorkLocationType());
        rec.setRemarks(dto.getRemarks());
        rec.setCreatedAt(dto.getCreatedAt());
        rec.setUpdatedAt(dto.getUpdatedAt());
        return rec;
    }

    private static LocalTime parseLocalTime(String value) {
        if (value == null || value.isBlank()) return null;
        return LocalTime.parse(value);
    }
}
