package com.webDevelopmentLearning.kintai.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 社員マスタを表すエンティティ（{@code users} テーブルおよび権限グループ結合結果に対応）。
 * 機密情報（HMAC値・パスワードハッシュ）は {@link JsonIgnore} により API レスポンスから除外される。
 */
@Data
public class User {
    /** 社員ID（主キー） */
    private Long id;
    /** 社員氏名（DB上は pgcrypto で暗号化保存） */
    private String name;
    /** 社員ふりがな・ひらがな（DB上は pgcrypto で暗号化保存） */
    private String nameKana;
    /** 氏名完全一致検索用の HMAC-SHA256 ブラインドインデックス */
    @JsonIgnore
    private String nameHmac;
    /** ふりがな先頭2文字の前方一致検索用 HMAC-SHA256 ブラインドインデックス */
    @JsonIgnore
    private String namePrefixHmac;
    /** ログインID */
    private String loginId;
    /** BCrypt ハッシュ化済みパスワード */
    @JsonIgnore
    private String passwordHash;
    /** 所属する権限グループID */
    private Long roleGroupId;
    /** 権限グループコード（JOIN で取得） */
    private String roleGroupCode;
    /** 権限グループ名（JOIN で取得） */
    private String roleGroupName;
    /** 全社員の閲覧・管理権限フラグ（JOIN で取得） */
    private Boolean canViewAll;
    /** 作成日時 */
    private LocalDateTime createdAt;
}
