package com.webDevelopmentLearning.kintai.exception;

/**
 * 楽観的ロック（{@code updatedAt} の不一致）により更新・削除が競合した場合（HTTP 409 相当）に送出する例外。
 */
public class OptimisticLockConflictException extends RuntimeException {
    public OptimisticLockConflictException(String message) {
        super(message);
    }
}
