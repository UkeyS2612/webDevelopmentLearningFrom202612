import { afterEach, describe, expect, it, vi } from 'vitest'
import { ERROR_MESSAGES } from '../../constants/errorMessages'
import type { AttendanceFormState } from '../../types/attendance'
import { OptimisticLockError, setUnauthorizedHandler } from '../apiClient'
import {
  deleteAttendance,
  fetchUsers,
  saveAttendance,
} from '../attendanceApi'

function mockJsonResponse(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

describe('attendanceApi', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  it('saveAttendance（新規）は id / updatedAt を除いたペイロードで POST し、月次配列を返す', async () => {
    const fetchMock = vi.fn().mockResolvedValue(mockJsonResponse(200, []))
    vi.stubGlobal('fetch', fetchMock)

    const form: AttendanceFormState = {
      userId: 1,
      workDate: '2026-12-01',
      startTime: '09:00',
      endTime: '18:00',
      endDate: '2026-12-01',
      breakMinutes: 60,
      lateNightBreakMinutes: 0,
      attendanceType: '通常勤務',
      workLocationType: '出社',
      remarks: '',
    }

    const res = await saveAttendance(form)
    expect(res).toEqual([])
    expect(fetchMock).toHaveBeenCalledTimes(1)

    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit]
    expect(url).toBe('/api/attendances')
    expect(init.method).toBe('POST')
    const sent = JSON.parse(String(init.body)) as Record<string, unknown>
    expect(sent).not.toHaveProperty('id')
    expect(sent).not.toHaveProperty('updatedAt')
  })

  it('saveAttendance（更新）は updatedAt を含めて PUT する', async () => {
    const fetchMock = vi.fn().mockResolvedValue(mockJsonResponse(200, []))
    vi.stubGlobal('fetch', fetchMock)

    const form: AttendanceFormState = {
      id: 10,
      userId: 1,
      workDate: '2026-12-01',
      startTime: '09:00',
      endTime: '18:00',
      endDate: '2026-12-01',
      breakMinutes: 60,
      lateNightBreakMinutes: 0,
      attendanceType: '通常勤務',
      workLocationType: '出社',
      remarks: '更新',
      updatedAt: '2026-12-01T10:00:00',
    }

    await saveAttendance(form)
    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit]
    expect(url).toBe('/api/attendances/10')
    expect(init.method).toBe('PUT')
    const sent = JSON.parse(String(init.body)) as Record<string, unknown>
    expect(sent.updatedAt).toBe('2026-12-01T10:00:00')
  })

  it('409 Conflict 時は OptimisticLockError をスローする（保存・削除共通）', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(mockJsonResponse(409, { message: '競合しました' }))
    )

    await expect(deleteAttendance(10)).rejects.toBeInstanceOf(OptimisticLockError)
  })

  it('Vite プロキシ未接続時（非JSON 500）は BACKEND_UNREACHABLE エラーを投げる', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(new Response('Proxy error', { status: 500 }))
    )

    await expect(fetchUsers()).rejects.toThrow(ERROR_MESSAGES.BACKEND_UNREACHABLE)
  })

  it('認証API以外で 401 を受け取ったら onUnauthorized ハンドラが呼ばれる', async () => {
    const onUnauth = vi.fn()
    setUnauthorizedHandler(onUnauth)

    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(mockJsonResponse(401, { message: 'ログインが必要です。' }))
    )

    await expect(fetchUsers()).rejects.toThrow('ログインが必要です。')
    expect(onUnauth).toHaveBeenCalledTimes(1)
  })

  it('全 API リクエストに CSRF 対策カスタムヘッダ X-Requested-With が付与される', async () => {
    const fetchMock = vi.fn().mockResolvedValue(mockJsonResponse(200, []))
    vi.stubGlobal('fetch', fetchMock)

    await fetchUsers()

    const [, init] = fetchMock.mock.calls[0] as [string, RequestInit]
    const headers = new Headers(init.headers)
    expect(headers.get('X-Requested-With')).toBe('XMLHttpRequest')
  })
})
