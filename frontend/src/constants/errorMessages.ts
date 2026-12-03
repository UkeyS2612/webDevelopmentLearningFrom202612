/**
 * フロントエンド画面表示用の共通エラーメッセージ定数。
 * バックエンドから詳細な message が返らない場合のフォールバック文言や、
 * サーバー未接続時の案内文言を一元管理する。
 */
export const ERROR_MESSAGES = {
  BACKEND_UNREACHABLE:
    'バックエンドサーバーに接続できません。Spring Boot が起動しているか確認してください。',
  FETCH_USERS_FAILED: 'ユーザー一覧の取得に失敗しました',
  FETCH_ATTENDANCES_FAILED: '勤怠データの取得に失敗しました',
  OPTIMISTIC_LOCK_CONFLICT: '他の操作によりデータが更新または削除されています。',
  SAVE_FAILED: '保存に失敗しました',
  DELETE_FAILED: '削除に失敗しました',
  LOGIN_FAILED: 'ログインに失敗しました',
  USER_SAVE_FAILED: '社員情報の保存に失敗しました',
  USER_DELETE_FAILED: '社員の削除に失敗しました',
  FETCH_ROLE_GROUPS_FAILED: '権限グループ一覧の取得に失敗しました',
  ROLE_GROUP_SAVE_FAILED: '権限グループの保存に失敗しました',
  ROLE_GROUP_DELETE_FAILED: '権限グループの削除に失敗しました',
  EXPORT_FAILED: 'Excel 出力に失敗しました',
} as const
