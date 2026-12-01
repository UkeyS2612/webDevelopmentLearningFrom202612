package com.webDevelopmentLearning.kintai.constant;

/**
 * バックエンド共通のエラーメッセージ定義
 */
public final class ErrorMessages {

    private ErrorMessages() {
    }

    public static final String WORK_DATE_ALREADY_EXISTS =
            "この日付のデータは既に登録されています。画面を再読み込みしてください。";
    public static final String OPTIMISTIC_LOCK_KEY_MISSING =
            "排他制御キー (updatedAt) が指定されていません。";
    public static final String OPTIMISTIC_LOCK_CONFLICT =
            "他の操作によりデータが更新または削除されています。最新データを再取得してください。";
    public static final String USER_REQUIRED =
            "ユーザーは必須です。";
    public static final String USER_NOT_FOUND =
            "指定されたユーザーが存在しません。";
    public static final String WORK_DATE_REQUIRED =
            "勤務日は必須です。";
    public static final String INVALID_ATTENDANCE_TYPE =
            "勤怠区分が不正です。";
    public static final String INVALID_WORK_LOCATION_TYPE =
            "在宅区分が不正です。";
    public static final String NEGATIVE_BREAK_MINUTES =
            "休憩時間は 0 以上で指定してください。";
    public static final String END_DATE_BEFORE_WORK_DATE =
            "終了日は勤務日以降の日付を指定してください。";
    public static final String END_TIME_BEFORE_START_TIME =
            "終了時刻は開始時刻以降を指定してください。";
}
