import { ERROR_MESSAGES } from '../constants/errorMessages'
import type {
  AttendanceRecord,
  LoginPayload,
  RoleGroup,
  RoleGroupSavePayload,
  User,
  UserPageResponse,
  UserSavePayload,
} from '../types/attendance'

export class OptimisticLockError extends Error {
  constructor(message: string) {
    super(message)
    this.name = 'OptimisticLockError'
  }
}

let onUnauthorized: (() => void) | null = null

export function setUnauthorizedHandler(handler: () => void): void {
  onUnauthorized = handler
}

function isBackendUnreachableResponse(res: Response): boolean {
  if (res.status >= 502) return true
  if (res.status === 500) {
    const contentType = res.headers.get('content-type') || ''
    return !contentType.includes('application/json')
  }
  return false
}

async function parseErrorMessage(res: Response, fallback: string): Promise<string> {
  const errBody = (await res.json().catch(() => null)) as { message?: string } | null
  return errBody?.message || `${fallback} (HTTP ${res.status})`
}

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

  if (res.status === 401 && !url.startsWith('/api/auth/')) {
    onUnauthorized?.()
  }

  return res
}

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

export async function logout(): Promise<void> {
  await requestApi('/api/auth/logout', { method: 'POST' })
}

export async function fetchUsers(prefix?: string): Promise<User[]> {
  const trimmed = prefix?.trim()
  const url = trimmed ? `/api/users?prefix=${encodeURIComponent(trimmed)}` : '/api/users'
  const res = await requestApi(url)
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.FETCH_USERS_FAILED))
  }
  return (await res.json()) as User[]
}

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

export async function createUser(payload: UserSavePayload): Promise<User> {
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

export async function updateUser(id: number, payload: UserSavePayload): Promise<User> {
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

export async function deleteUser(id: number): Promise<void> {
  const res = await requestApi(`/api/users/${id}`, { method: 'DELETE' })
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.USER_DELETE_FAILED))
  }
}

export async function fetchRoleGroups(): Promise<RoleGroup[]> {
  const res = await requestApi('/api/role-groups')
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.FETCH_ROLE_GROUPS_FAILED))
  }
  return (await res.json()) as RoleGroup[]
}

export async function createRoleGroup(payload: RoleGroupSavePayload): Promise<RoleGroup> {
  const res = await requestApi('/api/role-groups', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  })
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.ROLE_GROUP_SAVE_FAILED))
  }
  return (await res.json()) as RoleGroup
}

export async function updateRoleGroup(
  id: number,
  payload: RoleGroupSavePayload
): Promise<RoleGroup> {
  const res = await requestApi(`/api/role-groups/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  })
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.ROLE_GROUP_SAVE_FAILED))
  }
  return (await res.json()) as RoleGroup
}

export async function deleteRoleGroup(id: number): Promise<void> {
  const res = await requestApi(`/api/role-groups/${id}`, { method: 'DELETE' })
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.ROLE_GROUP_DELETE_FAILED))
  }
}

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
 * データが既に存在すれば更新 (PUT)、なければ登録 (POST) を行う
 */
export async function saveAttendance(record: AttendanceRecord): Promise<AttendanceRecord> {
  const payload: AttendanceRecord = {
    ...record,
    startTime: record.startTime || null,
    endTime: record.endTime || null,
    endDate: record.endDate || record.workDate,
    breakMinutes: Number(record.breakMinutes) || 0,
    lateNightBreakMinutes: Number(record.lateNightBreakMinutes) || 0,
    remarks: record.remarks || '',
  }

  const isUpdate = Boolean(payload.id)
  const url = isUpdate ? `/api/attendances/${payload.id}` : '/api/attendances'
  const method = isUpdate ? 'PUT' : 'POST'

  const res = await requestApi(url, {
    method,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  })

  if (res.status === 409) {
    throw new OptimisticLockError(
      await parseErrorMessage(res, ERROR_MESSAGES.OPTIMISTIC_LOCK_CONFLICT)
    )
  }

  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.SAVE_FAILED))
  }

  return (await res.json()) as AttendanceRecord
}

export async function deleteAttendance(id: number): Promise<void> {
  const res = await requestApi(`/api/attendances/${id}`, { method: 'DELETE' })
  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, ERROR_MESSAGES.DELETE_FAILED))
  }
}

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
