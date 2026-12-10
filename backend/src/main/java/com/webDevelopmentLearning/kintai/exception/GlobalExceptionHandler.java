package com.webDevelopmentLearning.kintai.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;

import java.time.DateTimeException;
import java.util.Map;

/**
 * コントローラ全体で発生した例外を捕捉し、統一された JSON 形式（{@code {"message": ...}}）の
 * HTTP レスポンスへ変換するグローバル例外ハンドラ。
 * 個別の Controller や Service に try-catch を書かず、例外を上位へスローして一括処理するための仕組み。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 楽観的ロック競合発生時に HTTP 409 (Conflict) を返す。
     *
     * @param ex 楽観的ロック競合例外
     * @return エラーメッセージを含むレスポンス
     */
    @ExceptionHandler(OptimisticLockConflictException.class)
    public ResponseEntity<Map<String, String>> handleConflict(OptimisticLockConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", ex.getMessage()));
    }

    /**
     * 同時リクエスト等による DB 一意制約／整合性違反発生時に HTTP 409 (Conflict) を返す。
     *
     * @param ex データ整合性違反例外
     * @return エラーメッセージを含むレスポンス
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        log.warn("データ整合性違反が発生しました: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", ErrorMessages.DATA_INTEGRITY_CONFLICT));
    }

    /**
     * 入力値バリデーションエラー等の不正引数時に HTTP 400 (Bad Request) を返す。
     *
     * @param ex 不正引数例外
     * @return エラーメッセージを含むレスポンス
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("message", ex.getMessage()));
    }

    /**
     * 不正な年月や時刻フォーマット（{@code DateTimeParseException} 含む）時に HTTP 400 (Bad Request) を返す。
     *
     * @param ex 日時例外
     * @return エラーメッセージを含むレスポンス
     */
    @ExceptionHandler(DateTimeException.class)
    public ResponseEntity<Map<String, String>> handleDateTimeException(DateTimeException ex) {
        log.warn("日時フォーマットまたは範囲の不正を検知しました: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("message", ErrorMessages.INVALID_DATE_OR_TIME_FORMAT));
    }

    /**
     * 未ログイン・セッション切れ時に HTTP 401 (Unauthorized) を返す。
     *
     * @param ex 認証エラー例外
     * @return エラーメッセージを含むレスポンス
     */
    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<Map<String, String>> handleUnauthorized(UnauthorizedException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("message", ex.getMessage()));
    }

    /**
     * 指定 ID 等のリソースが DB に存在しない場合に HTTP 404 (Not Found) を返す。
     *
     * @param ex リソース未存在例外
     * @return エラーメッセージを含むレスポンス
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("message", ex.getMessage()));
    }

    /**
     * 権限不足（一般ユーザーが管理者専用操作を実行しようとした等）時に HTTP 403 (Forbidden) を返す。
     *
     * @param ex 権限エラー例外
     * @return エラーメッセージを含むレスポンス
     */
    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<Map<String, String>> handleForbidden(ForbiddenException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("message", ex.getMessage()));
    }

    /**
     * 上記以外の予期しない例外（I/O エラーやシステム障害など）を一括で捕捉し、
     * ログ出力のうえ HTTP 500 (Internal Server Error) を返す。
     *
     * @param ex 捕捉された例外
     * @return エラーメッセージを含むレスポンス
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpected(Exception ex) {
        log.error("予期しないエラーが発生しました。", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", "システムエラーが発生しました。"));
    }
}
