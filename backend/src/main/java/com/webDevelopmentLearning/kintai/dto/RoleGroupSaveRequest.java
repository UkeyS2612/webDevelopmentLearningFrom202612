package com.webDevelopmentLearning.kintai.dto;

import lombok.Data;

/**
 * 権限グループの新規作成・更新APIのリクエストボディ。
 */
@Data
public class RoleGroupSaveRequest {
    /** 権限グループコード */
    private String code;
    /** 権限グループ名 */
    private String name;
    /** 全社員閲覧権限の有無 */
    private Boolean canViewAll;
}
