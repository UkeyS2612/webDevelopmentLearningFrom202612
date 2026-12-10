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

    public static final String LOGIN_FAILED =
            "ログインIDまたはパスワードが正しくありません。";
    public static final String UNAUTHORIZED =
            "ログインが必要です。";
    public static final String USER_NAME_REQUIRED =
            "氏名は必須です。";
    public static final String USER_NAME_KANA_REQUIRED =
            "ふりがな（ひらがな）は必須です。";
    public static final String USER_NAME_KANA_HIRAGANA_ONLY =
            "ふりがなはひらがなのみで入力してください。";
    public static final String LOGIN_ID_REQUIRED =
            "ログインIDは必須です。";
    public static final String PASSWORD_REQUIRED =
            "パスワードは必須です。";
    public static final String LOGIN_ID_ALREADY_EXISTS =
            "このログインIDは既に使用されています。";
    public static final String USER_HAS_ATTENDANCE_RECORDS =
            "勤怠データが登録されている社員は削除できません。";
    public static final String CANNOT_DELETE_LAST_USER =
            "最後の1名の社員は削除できません。";

    public static final String FORBIDDEN =
            "この操作を実行する権限がありません。";
    public static final String CSRF_HEADER_REQUIRED =
            "不正なリクエストです（CSRF検証ヘッダが不足しています）。";
    public static final String ROLE_GROUP_REQUIRED =
            "権限グループは必須です。";
    public static final String ROLE_GROUP_NOT_FOUND =
            "指定された権限グループが存在しません。";
    public static final String ROLE_GROUP_CODE_REQUIRED =
            "権限グループコードは必須です。";
    public static final String ROLE_GROUP_NAME_REQUIRED =
            "権限グループ名は必須です。";
    public static final String ROLE_GROUP_CODE_ALREADY_EXISTS =
            "この権限グループコードは既に使用されています。";
    public static final String ROLE_GROUP_NAME_ALREADY_EXISTS =
            "この権限グループ名は既に登録されています。";
    public static final String ROLE_GROUP_IN_USE =
            "社員に割り当てられている権限グループは削除できません。";
    public static final String ROLE_GROUP_SYSTEM_PROTECTED =
            "初期権限グループ（管理者・一般）は削除できません。";
    public static final String NO_UPDATE_FIELDS =
            "修正後の項目を1つ以上入力してください。";
    public static final String INVALID_DATE_OR_TIME_FORMAT =
            "日付または時刻の形式が不正です。";
    public static final String DATA_INTEGRITY_CONFLICT =
            "他の操作と競合したため保存できませんでした。画面を再読み込みしてください。";
}
