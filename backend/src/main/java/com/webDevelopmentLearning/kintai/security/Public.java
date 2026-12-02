package com.webDevelopmentLearning.kintai.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 認証（ログイン）なしでアクセスを許可するコントローラ／メソッドに付与するアノテーション。
 * {@link AuthInterceptor} がこのアノテーションを検知した場合、セッション検証をスキップする。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Public {
}
