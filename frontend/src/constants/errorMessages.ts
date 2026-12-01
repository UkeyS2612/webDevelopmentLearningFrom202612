export const ERROR_MESSAGES = {
  BACKEND_UNREACHABLE:
    'バックエンドサーバーに接続できません。Spring Boot が起動しているか確認してください。',
  FETCH_USERS_FAILED: 'ユーザー一覧の取得に失敗しました',
  FETCH_ATTENDANCES_FAILED: '勤怠データの取得に失敗しました',
  OPTIMISTIC_LOCK_CONFLICT: '他の操作によりデータが更新または削除されています。',
  SAVE_FAILED: '保存に失敗しました',
  DELETE_FAILED: '削除に失敗しました',
} as const
