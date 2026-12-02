package com.webDevelopmentLearning.kintai.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC に関する全体設定（CORS など）を定義する設定クラス。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /**
     * フロントエンド開発サーバー（Vite）からの API リクエストを許可する CORS 設定を登録する。
     * セッション Cookie を送受信するため {@code allowCredentials(true)} を有効化している。
     *
     * @param registry CORS 設定レジストリ
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("http://localhost:5173", "http://127.0.0.1:5173")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
    }
}
