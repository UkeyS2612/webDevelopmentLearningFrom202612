/**
 * バックエンド API 通信クライアント。
 *
 * axios 等の外部 HTTP ライブラリは導入せず、ブラウザ標準の `fetch` を共通ラッパー `requestApi` で
 * 包むことで、セッション Cookie 送信・バックエンド未接続検知・401 検知を一元管理している。
 */
import { ERROR_MESSAGES } from '../constants/errorMessages'
import type {
  AttendanceCreatePayload,
  AttendanceFormState,
  AttendanceRecord,
  AttendanceUpdatePayload,
  LoginPayload,
  RoleGroup,
  User,
  UserCreatePayload,
  UserPageResponse,
  UserUpdatePayload,
} from '../types/attendance'

/**
 * 楽観的ロック競合（HTTP 409 Conflict）を表す専用エラークラス。
 */
export class OptimisticLockError extends Error {
  constructor(message: string) {
    super(message)
    this.name = 'OptimisticLockError'
  }
}

/** 401 未認証レスポンス受信時に呼び出されるコールバック（ルーター側で登録） */
let onUnauthorized: (() => void) | null = null

/**
 * 認証API以外で 401 を受け取った際のログアウト誘導ハンドラを登録する。
 */
export function setUnauthorizedHandler(handler: () => void): void {
  onUnauthorized = handler
}

/**
 * Vite プロキシ経由でバックエンド未起動時などに返る 502+ または非 JSON 500 レスポンスを判定する。
 */
function isBackendUnreachableResponse(res: Response): boolean {
  if (res.status >= 502) return true
  if (res.status === 500) {
    const contentType = res.headers.get('content-type') || ''
    return !contentType.includes('application/json')
  }
  return false
}

/** レスポンス JSON の message フィールドを取り出し、取得できない場合はフォールバック文言を返す */
async function parseErrorMessage(res: Response, fallback: string): Promise<string> {
  const errBody = (await res.json().catch(() => null)) as { message?: string } | null
  return errBody?.message || `${fallback} (HTTP ${res.status})`
}

/**
 * セッション Cookie 付き（{@code credentials: 'include'}）で API を呼び出す共通ラッパー。
 * サーバー到達不可や 401 セッション切れを共通ハンドリングする。
 */
async function requestApi(url: string, init?: RequestInit): Promise<Response> {
  let res: Response
  try {
    res = await fetch(url, {
      credentials: 'include',
      ...init,
    })
  } catch {
    throw new Error(ERROR_MESSAGES.BACKEND_UNREACHABLE)
  }

  if (isBackendUnreachableResponse(res)) {
    throw new Error(ERROR_MESSAGES.BACKEND_UNREACHABLE)
  }

  // 認証系API以外で 401 が返った場合はセッション切れとみなしログイン画面へ戻す
  if (res.status === 401 && !url.startsWith('/api/auth/')) {
    onUnauthorized?.()
  }

  return res
}

// =============================================================================
// 認証系 API
// =============================================================================

/** 現在のログイン中ユーザー情報を取得する（未ログイン時は null） */
export async function fetchCurrentUser(): Promise<User | null> {
  const res = await requestApi('/api/auth/me')
  if (res.status === 401) {
    return null
  }
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.LOGIN_FAILED))
  }
  return (await res.json()) as User
}

/** ログイン ID とパスワードで認証し、セッション Cookie を確立した上でユーザー情報を返す */
export async function login(payload: LoginPayload): Promise<User> {
  const res = await requestApi('/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  })
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.LOGIN_FAILED))
  }
  return (await res.json()) as User
}

/** サーバー側のセッションを破棄してログアウトする */
export async function logout(): Promise<void> {
  await requestApi('/api/auth/logout', { method: 'POST' })
}

// =============================================================================
// 社員・権限グループマスタ API
// =============================================================================

/** 社員一覧を取得する（prefix 指定時はひらがな前方2文字のブラインドインデックスで絞り込み） */
export async function fetchUsers(prefix?: string): Promise<User[]> {
  const trimmed = prefix?.trim()
  const url = trimmed ? `/api/users?prefix=${encodeURIComponent(trimmed)}` : '/api/users'
  const res = await requestApi(url)
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.FETCH_USERS_FAILED))
  }
  return (await res.json()) as User[]
}

/** 社員一覧をページネーション付きで取得する（社員一覧画面用） */
export async function fetchUsersPage(
  page: number,
  size: number,
  prefix?: string
): Promise<UserPageResponse> {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  })
  const trimmed = prefix?.trim()
  if (trimmed) {
    params.set('prefix', trimmed)
  }
  const res = await requestApi(`/api/users/page?${params.toString()}`)
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.FETCH_USERS_FAILED))
  }
  return (await res.json()) as UserPageResponse
}

/** 新規社員を登録する（管理者専用） */
export async function createUser(payload: UserCreatePayload): Promise<User> {
  const res = await requestApi('/api/users', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  })
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.USER_SAVE_FAILED))
  }
  return (await res.json()) as User
}

/** 指定社員の情報を部分更新（PATCH）する（管理者専用） */
export async function updateUser(id: number, payload: UserUpdatePayload): Promise<User> {
  const res = await requestApi(`/api/users/${id}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  })
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.USER_SAVE_FAILED))
  }
  return (await res.json()) as User
}

/** 指定社員を削除する（管理者専用） */
export async function deleteUser(id: number): Promise<void> {
  const res = await requestApi(`/api/users/${id}`, { method: 'DELETE' })
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.USER_DELETE_FAILED))
  }
}

/** 権限グループ一覧（管理者／一般など）を取得する */
export async function fetchRoleGroups(): Promise<RoleGroup[]> {
  const res = await requestApi('/api/role-groups')
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.FETCH_ROLE_GROUPS_FAILED))
  }
  return (await res.json()) as RoleGroup[]
}

// =============================================================================
// 勤怠 CRUD API
// =============================================================================

/** 指定社員・指定年月の月次勤怠データ一覧を取得する */
export async function fetchMonthlyAttendances(
  userId: number,
  year: number,
  month: number
): Promise<AttendanceRecord[]> {
  const res = await requestApi(`/api/attendances?userId=${userId}&year=${year}&month=${month}`)
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.FETCH_ATTENDANCES_FAILED))
  }
  return (await res.json()) as AttendanceRecord[]
}

/**
 * データが既に存在すれば更新 (PUT: AttendanceUpdatePayload)、
 * なければ登録 (POST: AttendanceCreatePayload) を行い、処理後の対象月の勤怠一覧を返す。
 * （レスポンスとして最新一覧をそのまま受け取ることで、再取得の追加通信なしに 1 往復で画面更新を完結させる）
 */
export async function saveAttendance(record: AttendanceFormState): Promise<AttendanceRecord[]> {
  const basePayload: AttendanceCreatePayload = {
    userId: record.userId,
    workDate: record.workDate,
    startTime: record.startTime || null,
    endTime: record.endTime || null,
    endDate: record.endDate || record.workDate,
    breakMinutes: Number(record.breakMinutes) || 0,
    lateNightBreakMinutes: Number(record.lateNightBreakMinutes) || 0,
    attendanceType: record.attendanceType,
    workLocationType:
      record.attendanceType === '有給休暇' || record.attendanceType === '欠勤'
        ? null
        : record.workLocationType || '出社',
    remarks: record.remarks || '',
  }

  const isUpdate = Boolean(record.id)
  const url = isUpdate ? `/api/attendances/${record.id}` : '/api/attendances'
  const method = isUpdate ? 'PUT' : 'POST'
  const body: AttendanceCreatePayload | AttendanceUpdatePayload = isUpdate
    ? { ...basePayload, updatedAt: record.updatedAt ?? '' }
    : basePayload

  const res = await requestApi(url, {
    method,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })

  if (res.status === 409) {
    throw new OptimisticLockError(
      await parseErrorMessage(res, ERROR_MESSAGES.OPTIMISTIC_LOCK_CONFLICT)
    )
  }

  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.SAVE_FAILED))
  }

  return (await res.json()) as AttendanceRecord[]
}

/**
 * 指定IDの勤怠データを削除し、削除後の対象月の勤怠一覧を返す（1往復で画面更新を完結させる）。
 * 既に別操作で削除済みの場合は OptimisticLockError をスローする。
 */
export async function deleteAttendance(id: number): Promise<AttendanceRecord[]> {
  const res = await requestApi(`/api/attendances/${id}`, { method: 'DELETE' })
  if (res.status === 409) {
    throw new OptimisticLockError(
      await parseErrorMessage(res, ERROR_MESSAGES.OPTIMISTIC_LOCK_CONFLICT)
    )
  }
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.DELETE_FAILED))
  }
  return (await res.json()) as AttendanceRecord[]
}

// =============================================================================
// Excel エクスポート
// =============================================================================

/** ダウンロード用フォールバックファイル名に付与するタイムスタンプ（yyyyMMddHHmmss.SSS）を生成する */
function formatExportTimestamp(date: Date): string {
  const yyyy = String(date.getFullYear())
  const mm = String(date.getMonth() + 1).padStart(2, '0')
  const dd = String(date.getDate()).padStart(2, '0')
  const hh = String(date.getHours()).padStart(2, '0')
  const mi = String(date.getMinutes()).padStart(2, '0')
  const ss = String(date.getSeconds()).padStart(2, '0')
  const sss = String(date.getMilliseconds()).padStart(3, '0')
  return `${yyyy}${mm}${dd}${hh}${mi}${ss}.${sss}`
}

/** レスポンスの Content-Disposition ヘッダから UTF-8 / ASCII ファイル名を抽出する */
function extractDownloadFilename(
  contentDisposition: string | null,
  fallback: string
): string {
  if (!contentDisposition) return fallback
  const utf8Match = contentDisposition.match(/filename\*=UTF-8''([^;\s]+)/i)
  if (utf8Match?.[1]) {
    try {
      return decodeURIComponent(utf8Match[1].replace(/^"|"$/g, ''))
    } catch {
      return utf8Match[1]
    }
  }
  const asciiMatch = contentDisposition.match(/filename="?([^";\r\n]+)"?/i)
  if (asciiMatch?.[1]) {
    return asciiMatch[1]
  }
  return fallback
}

/** 指定社員・指定年月の月次勤務表 Excel (.xlsx) をダウンロードする */
export async function downloadAttendanceExcel(
  userId: number,
  year: number,
  month: number
): Promise<void> {
  const res = await requestApi(
    `/api/attendances/export?userId=${userId}&year=${year}&month=${month}`
  )
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.EXPORT_FAILED))
  }

  // Blob から一時 URL を生成し、隠し <a> タグ経由でブラウザダウンロードを発火させる
  const blob = await res.blob()
  const fallback = `kintai_${year}-${String(month).padStart(2, '0')}_${formatExportTimestamp(new Date())}.xlsx`
  const filename = extractDownloadFilename(res.headers.get('content-disposition'), fallback)
  const objectUrl = URL.createObjectURL(blob)
  try {
    const a = document.createElement('a')
    a.href = objectUrl
    a.download = filename
    document.body.appendChild(a)
    a.click()
    a.remove()
  } finally {
    URL.revokeObjectURL(objectUrl)
  }
}
