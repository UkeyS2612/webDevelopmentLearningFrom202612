import type { AttendanceRecord } from '../types/attendance'

const STORAGE_KEY = 'kintai_local_fallback_records'

export class OptimisticLockError extends Error {
  constructor(message: string) {
    super(message)
    this.name = 'OptimisticLockError'
  }
}

function loadLocalRecords(): AttendanceRecord[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? (JSON.parse(raw) as AttendanceRecord[]) : []
  } catch {
    return []
  }
}

function saveLocalRecords(records: AttendanceRecord[]): void {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(records))
}

function isBackendUnreachableResponse(res: Response): boolean {
  if (res.status >= 502) return true
  if (res.status === 500) {
    const contentType = res.headers.get('content-type') || ''
    return !contentType.includes('application/json')
  }
  return false
}

export interface ApiResult<T> {
  data: T
  isOfflineDemo: boolean
}

export async function fetchMonthlyAttendances(
  year: number,
  month: number
): Promise<ApiResult<AttendanceRecord[]>> {
  try {
    const res = await fetch(`/api/attendances?year=${year}&month=${month}`)
    if (!res.ok) throw new Error(`HTTP ${res.status}`)
    const data = (await res.json()) as AttendanceRecord[]
    return { data, isOfflineDemo: false }
  } catch {
    const prefix = `${year}-${String(month).padStart(2, '0')}`
    const local = loadLocalRecords()
      .filter((r) => r.workDate.startsWith(prefix))
      .sort((a, b) => a.workDate.localeCompare(b.workDate))
    return { data: local, isOfflineDemo: true }
  }
}

/**
 * データが既に存在すれば更新 (PUT)、なければ登録 (POST) を行う
 */
export async function saveAttendance(
  record: AttendanceRecord
): Promise<ApiResult<AttendanceRecord>> {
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
    if (isBackendUnreachableResponse(res)) {
      throw new Error('Backend unreachable')
    }
  } catch {
    // ネットワークエラー・プロキシ接続失敗（Spring Boot 未起動）時はローカルプレビューに保存
    const records = loadLocalRecords()
    const now = new Date().toISOString()
    if (isUpdate) {
      const idx = records.findIndex((r) => r.id === payload.id)
      if (idx < 0 || records[idx].updatedAt !== payload.updatedAt) {
        throw new OptimisticLockError(
          '他の操作によりデータが更新または削除されています。最新データを再取得してください。'
        )
      }
      const updated: AttendanceRecord = { ...payload, updatedAt: now }
      records[idx] = updated
      saveLocalRecords(records)
      return { data: updated, isOfflineDemo: true }
    } else {
      const created: AttendanceRecord = {
        ...payload,
        id: Date.now(),
        createdAt: now,
        updatedAt: now,
      }
      records.push(created)
      saveLocalRecords(records)
      return { data: created, isOfflineDemo: true }
    }
  }

  if (res.status === 409) {
    const errBody = (await res.json().catch(() => null)) as { message?: string } | null
    throw new OptimisticLockError(
      errBody?.message || '他の操作によりデータが更新または削除されています。'
    )
  }

  if (!res.ok) {
    const errBody = (await res.json().catch(() => null)) as { message?: string } | null
    throw new Error(errBody?.message || `保存に失敗しました (HTTP ${res.status})`)
  }

  const data = (await res.json()) as AttendanceRecord
  return { data, isOfflineDemo: false }
}

export async function deleteAttendance(id: number): Promise<ApiResult<void>> {
  let res: Response
  try {
    res = await fetch(`/api/attendances/${id}`, { method: 'DELETE' })
    if (isBackendUnreachableResponse(res)) {
      throw new Error('Backend unreachable')
    }
  } catch {
    const records = loadLocalRecords().filter((r) => r.id !== id)
    saveLocalRecords(records)
    return { data: undefined, isOfflineDemo: true }
  }

  if (!res.ok) {
    const errBody = (await res.json().catch(() => null)) as { message?: string } | null
    throw new Error(errBody?.message || `削除に失敗しました (HTTP ${res.status})`)
  }
  return { data: undefined, isOfflineDemo: false }
}
