package com.webDevelopmentLearning.kintai.exception;

/**
 * ログイン済みだが操作権限が不足している場合（HTTP 403 相当）に送出する例外。
 */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
