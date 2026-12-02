package com.webDevelopmentLearning.kintai.exception;

/**
 * 未認証またはログイン失敗時（HTTP 401 相当）に送出する例外。
 */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
