package com.webDevelopmentLearning.kintai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 勤怠管理システム（KINTAI）のバックエンド起動エントリーポイント。
 */
@SpringBootApplication
public class KintaiApplication {

    /**
     * Spring Boot アプリケーションを起動する。
     *
     * @param args コマンドライン引数
     */
    public static void main(String[] args) {
        SpringApplication.run(KintaiApplication.class, args);
    }
}
