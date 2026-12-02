package com.webDevelopmentLearning.kintai.dto;

import lombok.Data;

/**
 * ログインAPI（{@code POST /api/auth/login}）のリクエストボディ。
 */
@Data
public class LoginRequest {
    /** ログインID */
    private String loginId;
    /** 平文パスワード */
    private String password;
}
