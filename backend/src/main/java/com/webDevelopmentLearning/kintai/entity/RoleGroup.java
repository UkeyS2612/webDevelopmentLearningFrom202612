package com.webDevelopmentLearning.kintai.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 社員に割り当てる権限グループを表すエンティティ（{@code role_groups} テーブルに対応）。
 */
@Data
public class RoleGroup {
    /** 権限グループID（主キー） */
    private Long id;
    /** 権限グループコード（一意の識別子。例: ADMIN, GENERAL） */
    private String code;
    /** 画面表示用の権限グループ名 */
    private String name;
    /** 全社員の閲覧・管理権限を持つか（true: 管理者相当、false: 一般） */
    private Boolean canViewAll;
    /** 作成日時 */
    private LocalDateTime createdAt;
}
