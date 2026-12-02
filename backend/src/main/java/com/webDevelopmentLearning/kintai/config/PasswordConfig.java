package com.webDevelopmentLearning.kintai.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * パスワードのハッシュ化・照合に使用するエンコーダ設定クラス。
 */
@Configuration
public class PasswordConfig {

    /**
     * BCrypt 方式の {@link PasswordEncoder} Bean を生成する。
     *
     * @return BCryptPasswordEncoder インスタンス
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
