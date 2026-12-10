/**
 * アプリケーション全体の共有状態（簡易グローバルストア）を提供する Composable。
 *
 * 【構成上のポイント】
 * - 外部ストア（Pinia 等）を導入せず、モジュールスコープのリアクティブ変数（ref / computed）を
 *   シングルトンとして共有する構成としている。
 * - 初期データの自動取得フロー:
 *   1. `router.beforeEach` が初回遷移時に `ensureAuthChecked()` を呼び出し、`/api/auth/me` でログイン確認を行う
 *   2. ログイン済み（または `LoginView` での認証成功時）に `handleLoggedIn()` が社員一覧・権限グループを取得し、`selectedUserId` を設定する
 *   3. ファイル末尾の `watch([currentYear, currentMonth, selectedUserId], ...)` が `selectedUserId` の変化を検知し、
 *      自動的に `loadMonth()` を実行して月次勤怠データ（`records`）を取得する
 */
import { computed, ref, watch, type Ref } from 'vue'
import { OptimisticLockError } from '../api/apiClient'
import {
  fetchCurrentUser,
  fetchMonthlyAttendances,
  fetchRoleGroups,
  fetchUsers,
  logout,
} from '../api/attendanceApi'
import { ERROR_MESSAGES } from '../constants/errorMessages'
import {
  calcWorkingMinutes,
  type AttendanceRecord,
  type RoleGroup,
  type User,
} from '../types/attendance'

/** Date オブジェクトを API / HTML input 用の YYYY-MM-DD 文字列へ変換する */
export function formatDate(d: Date): string {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

/** 呼び出し時点の当日日付文字列（YYYY-MM-DD）を返す */
export function getTodayStr(): string {
  return formatDate(new Date())
}

const initialToday = new Date()

// =============================================================================
// アプリ全体で共有するシングルトンリアクティブ状態
// =============================================================================

// --- 認証状態 ---
const authChecked = ref(false)
let authCheckPromise: Promise<void> | null = null

const loggedInUser = ref<User | null>(null)
/** 管理者権限（全社員の閲覧・ユーザー管理が可能か） */
const canViewAll = computed(() => Boolean(loggedInUser.value?.canViewAll))

// --- 表示年月・マスタ・勤怠データ ---
const currentYear = ref(initialToday.getFullYear())
const currentMonth = ref(initialToday.getMonth() + 1)
const todayKey = ref(formatDate(initialToday))
const users = ref<User[]>([])
const roleGroups = ref<RoleGroup[]>([])
const selectedUserId = ref<number | null>(null)
const records = ref<AttendanceRecord[]>([])

// --- 共通 UI 状態（ローディング・API接続状態・トースト・日付選択予約） ---
const loading = ref(false)
const busyCount = ref(0)
/** 月次データ取得（watch対象）や更新系API通信が1件以上進行中か */
const isBusy = computed(() => busyCount.value > 0)
let loadMonthRequestId = 0
const apiConnected = ref(true)
const toastMessage = ref<string | null>(null)
const toastType = ref<'success' | 'error'>('success')
let toastTimerId: number | null = null
/** 月切替や社員切替など非同期再取得の完了後にフォームへ反映したい日付の予約枠 */
const pendingSelectDate = ref<string | null>(todayKey.value)

// =============================================================================
// 月次サマリー集計（AttendanceView / サイドメニューで共有）
// =============================================================================
/** 出勤日数（欠勤・有給休暇を除く登録件数） */
const workingDaysCount = computed(() =>
  records.value.filter(
    (r) => r.attendanceType !== '欠勤' && r.attendanceType !== '有給休暇'
  ).length
)

/** 月内の総実働時間（分） */
const totalWorkingMinutes = computed(() =>
  records.value.reduce((sum, r) => sum + (calcWorkingMinutes(r) ?? 0), 0)
)

/** 在宅勤務日数（有給休暇は除外） */
const remoteDaysCount = computed(() =>
  records.value.filter(
    (r) => r.workLocationType === '在宅' && r.attendanceType !== '有給休暇'
  ).length
)

/** 休暇・半休日数（有給休暇・午前半休・午後半休の合計件数） */
const leaveDaysCount = computed(() =>
  records.value.filter((r) =>
    ['有給休暇', '午前半休', '午後半休'].includes(r.attendanceType)
  ).length
)

// =============================================================================
// 共通 UI 通知・データ取得・セッション操作
// =============================================================================

/** トースト通知を表示し、一定時間後に自動で消去する */
function showToast(msg: string, type: 'success' | 'error' = 'success') {
  if (toastTimerId !== null) {
    window.clearTimeout(toastTimerId)
    toastTimerId = null
  }
  toastType.value = type
  toastMessage.value = msg
  toastTimerId = window.setTimeout(() => {
    toastTimerId = null
    if (toastMessage.value === msg) {
      toastMessage.value = null
    }
  }, type === 'error' ? 4500 : 2800)
}

/** 選択中の社員・年月の勤怠データを API から再取得する（後発リクエスト優先でレースコンディションを防止） */
async function loadMonth() {
  if (selectedUserId.value === null) return
  todayKey.value = getTodayStr()
  const requestId = ++loadMonthRequestId
  loading.value = true
  busyCount.value += 1
  try {
    const fetched = await fetchMonthlyAttendances(
      selectedUserId.value,
      currentYear.value,
      currentMonth.value
    )
    // より新しい取得リクエストが開始されていた場合は古い応答を破棄する
    if (requestId !== loadMonthRequestId) return
    records.value = fetched
    apiConnected.value = true
  } catch (err) {
    if (requestId !== loadMonthRequestId) return
    apiConnected.value = false
    records.value = []
    pendingSelectDate.value = null
    showToast(
      err instanceof Error ? err.message : ERROR_MESSAGES.FETCH_ATTENDANCES_FAILED,
      'error'
    )
  } finally {
    busyCount.value = Math.max(0, busyCount.value - 1)
    if (requestId === loadMonthRequestId) {
      loading.value = false
    }
  }
}

/** 社員一覧を取得し、現在の選択対象社員が一覧から消えていないか補正する */
async function loadUsers(preferredUserId?: number) {
  users.value = await fetchUsers()
  if (users.value.length === 0) {
    selectedUserId.value = null
    return
  }
  const targetId =
    preferredUserId && users.value.some((u) => u.id === preferredUserId)
      ? preferredUserId
      : selectedUserId.value && users.value.some((u) => u.id === selectedUserId.value)
        ? selectedUserId.value
        : users.value[0].id
  if (selectedUserId.value !== targetId) {
    selectedUserId.value = targetId
  }
}

/** 権限グループ一覧を取得する */
async function loadRoleGroups() {
  roleGroups.value = await fetchRoleGroups()
}

/** ログイン成功時（またはセッション復元時）に初期データを読み込む */
async function handleLoggedIn(user: User) {
  loggedInUser.value = user
  try {
    const today = getTodayStr()
    todayKey.value = today
    pendingSelectDate.value = today
    await Promise.all([loadUsers(user.id), loadRoleGroups()])
  } catch (err) {
    apiConnected.value = false
    showToast(
      err instanceof Error ? err.message : ERROR_MESSAGES.FETCH_USERS_FAILED,
      'error'
    )
  }
}

/** ログアウト時・401 セッション切れ時にメモリ上の認証・業務・UI状態をすべて初期化する */
function clearSessionState() {
  loadMonthRequestId++
  loggedInUser.value = null
  users.value = []
  roleGroups.value = []
  selectedUserId.value = null
  records.value = []
  const now = new Date()
  currentYear.value = now.getFullYear()
  currentMonth.value = now.getMonth() + 1
  todayKey.value = formatDate(now)
  pendingSelectDate.value = null
  loading.value = false
  apiConnected.value = true
  if (toastTimerId !== null) {
    window.clearTimeout(toastTimerId)
    toastTimerId = null
  }
  toastMessage.value = null
  toastType.value = 'success'
}

/** ログアウト API を呼び出し、成否にかかわらずセッション状態をクリアする */
async function handleLogout() {
  await logout().catch(() => undefined)
  clearSessionState()
}

/** 社員の作成・更新・削除後に社員一覧キャッシュとログイン中ユーザー情報を最新化する */
async function handleUsersUpdated() {
  await loadUsers()
  if (loggedInUser.value) {
    const updatedSelf = users.value.find((u) => u.id === loggedInUser.value?.id)
    if (updatedSelf) {
      loggedInUser.value = updatedSelf
    }
  }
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

// =============================================================================
// 年月ナビゲーション
// =============================================================================

/** 表示月を前月へ切り替える（1月の場合は前年12月へ） */
function prevMonth() {
  if (currentMonth.value === 1) {
    currentYear.value -= 1
    currentMonth.value = 12
  } else {
    currentMonth.value -= 1
  }
}

/** 表示月を翌月へ切り替える（12月の場合は翌年1月へ） */
function nextMonth() {
  if (currentMonth.value === 12) {
    currentYear.value += 1
    currentMonth.value = 1
  } else {
    currentMonth.value += 1
  }
}

/** 当月へ表示を戻し、当日日付をフォーム選択予約する */
function goToday() {
  const now = new Date()
  const targetYear = now.getFullYear()
  const targetMonth = now.getMonth() + 1
  const today = formatDate(now)
  todayKey.value = today
  pendingSelectDate.value = today
  if (currentYear.value !== targetYear || currentMonth.value !== targetMonth) {
    currentYear.value = targetYear
    currentMonth.value = targetMonth
  }
}

// =============================================================================
// 共通ローディング・グローバルエラーハンドリング・自動再取得ウォッチャー
// =============================================================================

/**
 * ローディングフラグの ON/OFF と二重実行防止・共通スピナー連携を担う共通ラッパー
 * （catch は書かず上位エラーハンドラに委譲する）。
 */
async function withLoading(loadingRef: Ref<boolean>, fn: () => Promise<void>): Promise<void> {
  if (loadingRef.value) return
  loadingRef.value = true
  busyCount.value += 1
  try {
    await fn()
  } finally {
    loadingRef.value = false
    busyCount.value = Math.max(0, busyCount.value - 1)
  }
}

/**
 * コンポーネント内で捕捉されなかったエラーを一括で吸い取り、トースト通知を行うグローバルハンドラ。
 * 楽観的ロック競合（OptimisticLockError）の場合は最新データの再取得も行う。
 */
export function handleGlobalError(err: unknown): void {
  if (err instanceof OptimisticLockError) {
    showToast(err.message, 'error')
    void loadMonth()
    return
  }
  const message = err instanceof Error ? err.message : '予期しないエラーが発生しました'
  showToast(message, 'error')
}

// 年・月・対象社員のいずれかが変更されたら自動的に月次勤怠を再取得する
// （初回ログイン時・セッション復元時に selectedUserId が null → ID へ変わったタイミングでも発火する）
watch([currentYear, currentMonth, selectedUserId], ([, , newUserId]) => {
  if (newUserId === null) return
  loadMonth()
})

/**
 * アプリ全体で共有する状態と操作関数を返す Composable。
 */
export function useAppState() {
  return {
    authChecked,
    loggedInUser,
    canViewAll,
    currentYear,
    currentMonth,
    todayKey,
    users,
    roleGroups,
    selectedUserId,
    records,
    loading,
    isBusy,
    apiConnected,
    toastMessage,
    toastType,
    pendingSelectDate,
    workingDaysCount,
    totalWorkingMinutes,
    remoteDaysCount,
    leaveDaysCount,
    showToast,
    loadMonth,
    loadUsers,
    loadRoleGroups,
    handleLoggedIn,
    clearSessionState,
    handleLogout,
    handleUsersUpdated,
    ensureAuthChecked,
    prevMonth,
    nextMonth,
    goToday,
    withLoading,
  }
}
