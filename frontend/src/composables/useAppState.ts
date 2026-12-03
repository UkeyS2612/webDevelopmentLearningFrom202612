import { computed, ref, type Ref } from 'vue'
import { fetchCurrentUser, logout } from '../api/attendanceApi'
import { ERROR_MESSAGES } from '../constants/errorMessages'
import type { User } from '../types/attendance'

/** Date オブジェクトを API / HTML input 用の YYYY-MM-DD 文字列へ変換する */
export function formatDate(d: Date): string {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

/** 当日の日付文字列（YYYY-MM-DD） */
export const todayStr = formatDate(new Date())

// --- 認証・共通UIのみを保持する最小限のグローバル状態 ---
const authChecked = ref(false)
let authCheckPromise: Promise<void> | null = null

const loggedInUser = ref<User | null>(null)
const canViewAll = computed(() => Boolean(loggedInUser.value?.canViewAll))

const apiConnected = ref(true)
const toastMessage = ref<string | null>(null)
const toastType = ref<'success' | 'error'>('success')

/** トースト通知を表示し、一定時間後に自動で消去する */
function showToast(msg: string, type: 'success' | 'error' = 'success') {
  toastType.value = type
  toastMessage.value = msg
  window.setTimeout(() => {
    if (toastMessage.value === msg) {
      toastMessage.value = null
    }
  }, type === 'error' ? 4500 : 2800)
}

/** ログイン成功時（またはセッション復元時）に認証状態を反映する */
async function handleLoggedIn(user: User) {
  loggedInUser.value = user
  apiConnected.value = true
}

/** ログイン中ユーザー自身の情報を再取得して同期する（プロフィール更新後など） */
async function refreshCurrentUser() {
  const me = await fetchCurrentUser()
  if (me) {
    loggedInUser.value = me
  }
}

function clearSessionState() {
  loggedInUser.value = null
}

async function handleLogout() {
  await logout().catch(() => undefined)
  clearSessionState()
}

/**
 * 初回ページ遷移時に一度だけ `/api/auth/me` を呼び出してログイン状態を確定する。
 * 同時呼び出し時は同じ Promise を共有して多重リクエストを防ぐ。
 */
async function ensureAuthChecked() {
  if (authChecked.value) return
  if (!authCheckPromise) {
    authCheckPromise = (async () => {
      try {
        const me = await fetchCurrentUser()
        if (me) {
          await handleLoggedIn(me)
        }
      } catch (err) {
        apiConnected.value = false
        showToast(
          err instanceof Error ? err.message : ERROR_MESSAGES.FETCH_USERS_FAILED,
          'error'
        )
      } finally {
        authChecked.value = true
      }
    })()
  }
  await authCheckPromise
}

/**
 * ローディングフラグの ON/OFF だけを担う共通ラッパー（catch は書かず上位エラーハンドラに委譲する）。
 */
async function withLoading(loadingRef: Ref<boolean>, fn: () => Promise<void>): Promise<void> {
  loadingRef.value = true
  try {
    await fn()
  } finally {
    loadingRef.value = false
  }
}

/**
 * コンポーネント内で捕捉されなかったエラーを一括で吸い取り、トースト通知を行うグローバルハンドラ。
 */
export function handleGlobalError(err: unknown): void {
  const message = err instanceof Error ? err.message : '予期しないエラーが発生しました'
  showToast(message, 'error')
}

/**
 * 認証状態と共通UI（トースト・ローディング制御・API接続状態）を返す Composable。
 *
 * 【本ブランチ（refactor/component-local-state）の設計意図】
 * アプリが巨大化（画面数・業務ドメインの増加）した場合にグローバル状態が肥大化（神ストア化）
 * するのを防ぐため、認証・共通UI以外の業務データ（勤怠一覧・社員一覧・権限グループ等）と
 * API 取得処理は各画面コンポーネント側のローカル状態へ分離している。
 */
export function useAppState() {
  return {
    authChecked,
    loggedInUser,
    canViewAll,
    apiConnected,
    toastMessage,
    toastType,
    showToast,
    handleLoggedIn,
    refreshCurrentUser,
    clearSessionState,
    handleLogout,
    ensureAuthChecked,
    withLoading,
  }
}
