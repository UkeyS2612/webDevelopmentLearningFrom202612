package com.webDevelopmentLearning.kintai.exception;

/**
 * 指定された ID 等のリソースが DB に存在しない場合にスローする例外。
 * {@link GlobalExceptionHandler} により HTTP 404 (Not Found) へ変換される。
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
