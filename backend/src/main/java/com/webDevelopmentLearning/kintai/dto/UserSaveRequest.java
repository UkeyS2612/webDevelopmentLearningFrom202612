package com.webDevelopmentLearning.kintai.dto;

import lombok.Data;

/**
 * 社員の新規登録・更新APIのリクエストボディ。
 */
@Data
public class UserSaveRequest {
    /** 社員氏名 */
    private String name;
    /** ふりがな（ひらがな） */
    private String nameKana;
    /** ログインID */
    private String loginId;
    /** パスワード（更新時は未入力なら変更しない） */
    private String password;
    /** 割り当てる権限グループID */
    private Long roleGroupId;
}
