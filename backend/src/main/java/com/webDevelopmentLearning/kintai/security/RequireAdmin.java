package com.webDevelopmentLearning.kintai.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 管理者権限（{@code canViewAll == true}）を必須とするコントローラ／メソッドに付与するアノテーション。
 * {@link AuthInterceptor} がコントローラ実行前に自動で権限チェック（未ログイン時 401 / 権限不足時 403）を行う。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireAdmin {
}
