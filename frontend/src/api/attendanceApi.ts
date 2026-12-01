import type { AttendanceRecord, User } from '../types/attendance'

export class OptimisticLockError extends Error {
  constructor(message: string) {
    super(message)
    this.name = 'OptimisticLockError'
  }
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

export async function fetchUsers(): Promise<User[]> {
  let res: Response
  try {
    res = await fetch('/api/users')
  } catch {
    throw new Error('バックエンドサーバーに接続できません。Spring Boot が起動しているか確認してください。')
  }

  if (isBackendUnreachableResponse(res)) {
    throw new Error('バックエンドサーバーに接続できません。Spring Boot が起動しているか確認してください。')
  }

  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, 'ユーザー一覧の取得に失敗しました'))
  }

  return (await res.json()) as User[]
}

export async function fetchMonthlyAttendances(
  userId: number,
  year: number,
  month: number
): Promise<AttendanceRecord[]> {
  let res: Response
  try {
    res = await fetch(`/api/attendances?userId=${userId}&year=${year}&month=${month}`)
  } catch {
    throw new Error('バックエンドサーバーに接続できません。Spring Boot が起動しているか確認してください。')
  }

  if (isBackendUnreachableResponse(res)) {
    throw new Error('バックエンドサーバーに接続できません。Spring Boot が起動しているか確認してください。')
  }

  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, '勤怠データの取得に失敗しました'))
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

  let res: Response
  try {
    res = await fetch(url, {
      method,
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    })
  } catch {
    throw new Error('バックエンドサーバーに接続できません。Spring Boot が起動しているか確認してください。')
  }

  if (isBackendUnreachableResponse(res)) {
    throw new Error('バックエンドサーバーに接続できません。Spring Boot が起動しているか確認してください。')
  }

  if (res.status === 409) {
    throw new OptimisticLockError(
      await parseErrorMessage(res, '他の操作によりデータが更新または削除されています。')
    )
  }

  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, '保存に失敗しました'))
  }

  return (await res.json()) as AttendanceRecord
}

export async function deleteAttendance(id: number): Promise<void> {
  let res: Response
  try {
    res = await fetch(`/api/attendances/${id}`, { method: 'DELETE' })
  } catch {
    throw new Error('バックエンドサーバーに接続できません。Spring Boot が起動しているか確認してください。')
  }

  if (isBackendUnreachableResponse(res)) {
    throw new Error('バックエンドサーバーに接続できません。Spring Boot が起動しているか確認してください。')
  }

  if (!res.ok) {
    throw new Error(await parseErrorMessage(res, '削除に失敗しました'))
  }
}
