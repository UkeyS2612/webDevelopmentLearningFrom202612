import { computed, ref, watch, type Ref } from 'vue'
import {
  OptimisticLockError,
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

const today = new Date()
/** 当日の日付文字列（YYYY-MM-DD） */
export const todayStr = formatDate(today)

// --- アプリ全体で共有するシングルトンリアクティブ状態 ---
const authChecked = ref(false)
let authCheckPromise: Promise<void> | null = null

const loggedInUser = ref<User | null>(null)
const canViewAll = computed(() => Boolean(loggedInUser.value?.canViewAll))

const currentYear = ref(today.getFullYear())
const currentMonth = ref(today.getMonth() + 1)
const users = ref<User[]>([])
const roleGroups = ref<RoleGroup[]>([])
const selectedUserId = ref<number | null>(null)
const records = ref<AttendanceRecord[]>([])
const loading = ref(false)
const apiConnected = ref(true)
const toastMessage = ref<string | null>(null)
const toastType = ref<'success' | 'error'>('success')
const pendingSelectDate = ref<string | null>(todayStr)

// --- 月次サマリー集計 ---
/** 出勤日数（欠勤・有給休暇を除く登録件数） */
const workingDaysCount = computed(() =>
  records.value.filter(
    (r) => r.attendanceType !== '欠勤' && r.attendanceType !== '有給休暇'
  ).length
)

const totalWorkingMinutes = computed(() =>
  records.value.reduce((sum, r) => sum + (calcWorkingMinutes(r) ?? 0), 0)
)

const remoteDaysCount = computed(() =>
  records.value.filter(
    (r) => r.workLocationType === '在宅' && r.attendanceType !== '有給休暇'
  ).length
)

const leaveDaysCount = computed(() =>
  records.value.filter((r) =>
    ['有給休暇', '午前半休', '午後半休'].includes(r.attendanceType)
  ).length
)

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

/** 選択中の社員・年月の勤怠データを API から再取得する */
async function loadMonth() {
  if (selectedUserId.value === null) return
  loading.value = true
  try {
    records.value = await fetchMonthlyAttendances(
      selectedUserId.value,
      currentYear.value,
      currentMonth.value
    )
    apiConnected.value = true
  } catch (err) {
    apiConnected.value = false
    records.value = []
    pendingSelectDate.value = null
    showToast(
      err instanceof Error ? err.message : ERROR_MESSAGES.FETCH_ATTENDANCES_FAILED,
      'error'
    )
  } finally {
    loading.value = false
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
    pendingSelectDate.value = todayStr
    await Promise.all([loadUsers(user.id), loadRoleGroups()])
  } catch (err) {
    apiConnected.value = false
    showToast(
      err instanceof Error ? err.message : ERROR_MESSAGES.FETCH_USERS_FAILED,
      'error'
    )
  }
}

function clearSessionState() {
  loggedInUser.value = null
  users.value = []
  roleGroups.value = []
  selectedUserId.value = null
  records.value = []
}

async function handleLogout() {
  await logout().catch(() => undefined)
  clearSessionState()
}

async function handleUsersUpdated() {
  await loadUsers()
  if (loggedInUser.value) {
    const updatedSelf = users.value.find((u) => u.id === loggedInUser.value?.id)
    if (updatedSelf) {
      loggedInUser.value = updatedSelf
    }
  }
}

async function handleRoleGroupsUpdated() {
  await loadRoleGroups()
  await handleUsersUpdated()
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

function prevMonth() {
  if (currentMonth.value === 1) {
    currentYear.value -= 1
    currentMonth.value = 12
  } else {
    currentMonth.value -= 1
  }
}

function nextMonth() {
  if (currentMonth.value === 12) {
    currentYear.value += 1
    currentMonth.value = 1
  } else {
    currentMonth.value += 1
  }
}

function goToday() {
  const targetYear = today.getFullYear()
  const targetMonth = today.getMonth() + 1
  pendingSelectDate.value = todayStr
  if (currentYear.value !== targetYear || currentMonth.value !== targetMonth) {
    currentYear.value = targetYear
    currentMonth.value = targetMonth
  }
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
    users,
    roleGroups,
    selectedUserId,
    records,
    loading,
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
    handleRoleGroupsUpdated,
    ensureAuthChecked,
    prevMonth,
    nextMonth,
    goToday,
    withLoading,
  }
}
