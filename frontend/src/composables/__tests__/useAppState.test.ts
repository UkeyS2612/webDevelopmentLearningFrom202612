// @vitest-environment jsdom
import { nextTick, ref } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { AttendanceRecord, RoleGroup, User } from '../../types/attendance'

const fetchCurrentUserMock = vi.fn()
const fetchMonthlyAttendancesMock = vi.fn()
const fetchUsersMock = vi.fn()
const fetchRoleGroupsMock = vi.fn()
const logoutMock = vi.fn()

vi.mock('../../api/attendanceApi', async () => {
  const actual = await vi.importActual<typeof import('../../api/attendanceApi')>(
    '../../api/attendanceApi'
  )
  return {
    ...actual,
    fetchCurrentUser: (...args: unknown[]) => fetchCurrentUserMock(...args),
    fetchMonthlyAttendances: (...args: unknown[]) => fetchMonthlyAttendancesMock(...args),
    fetchUsers: (...args: unknown[]) => fetchUsersMock(...args),
    fetchRoleGroups: (...args: unknown[]) => fetchRoleGroupsMock(...args),
    logout: (...args: unknown[]) => logoutMock(...args),
  }
})

const adminUser: User = {
  id: 1,
  name: '管理 太郎',
  nameKana: 'かんりたろう',
  loginId: 'admin',
  roleGroupId: 1,
  roleGroupCode: 'ADMIN',
  roleGroupName: '管理者',
  canViewAll: true,
}

const sampleRoleGroups: RoleGroup[] = [
  { id: 1, code: 'ADMIN', name: '管理者', canViewAll: true },
  { id: 2, code: 'GENERAL', name: '一般', canViewAll: false },
]

describe('useAppState', () => {
  beforeEach(() => {
    vi.resetModules()
    fetchCurrentUserMock.mockReset()
    fetchMonthlyAttendancesMock.mockReset()
    fetchUsersMock.mockReset()
    fetchRoleGroupsMock.mockReset()
    logoutMock.mockReset()
  })

  it('ensureAuthChecked は初回のみ /api/auth/me を呼び出してユーザーと初期データを読み込む', async () => {
    fetchCurrentUserMock.mockResolvedValue(adminUser)
    fetchUsersMock.mockResolvedValue([adminUser])
    fetchRoleGroupsMock.mockResolvedValue(sampleRoleGroups)
    fetchMonthlyAttendancesMock.mockResolvedValue([])

    const { useAppState } = await import('../useAppState')
    const state = useAppState()

    await Promise.all([state.ensureAuthChecked(), state.ensureAuthChecked()])

    expect(fetchCurrentUserMock).toHaveBeenCalledTimes(1)
    expect(state.authChecked.value).toBe(true)
    expect(state.loggedInUser.value).toEqual(adminUser)
    expect(state.canViewAll.value).toBe(true)
    expect(state.selectedUserId.value).toBe(1)
  })

  it('prevMonth / nextMonth で年跨ぎの年月移動が正しく行われる', async () => {
    const { useAppState } = await import('../useAppState')
    const state = useAppState()

    state.currentYear.value = 2026
    state.currentMonth.value = 1
    state.prevMonth()
    expect(state.currentYear.value).toBe(2025)
    expect(state.currentMonth.value).toBe(12)

    state.nextMonth()
    expect(state.currentYear.value).toBe(2026)
    expect(state.currentMonth.value).toBe(1)
  })

  it('月次サマリー集計で有給・欠勤を除外した出勤日数・在宅日数・実働時間を算出する', async () => {
    const { useAppState } = await import('../useAppState')
    const state = useAppState()

    const records: AttendanceRecord[] = [
      {
        id: 1,
        userId: 1,
        workDate: '2026-12-01',
        startTime: '09:00',
        endTime: '18:00',
        endDate: '2026-12-01',
        breakMinutes: 60,
        lateNightBreakMinutes: 0,
        attendanceType: '通常勤務',
        workLocationType: '在宅',
        remarks: '',
      },
      {
        id: 2,
        userId: 1,
        workDate: '2026-12-02',
        startTime: '',
        endTime: '',
        endDate: '2026-12-02',
        breakMinutes: 0,
        lateNightBreakMinutes: 0,
        attendanceType: '有給休暇',
        workLocationType: null,
        remarks: '',
      },
      {
        id: 3,
        userId: 1,
        workDate: '2026-12-03',
        startTime: '09:00',
        endTime: '13:00',
        endDate: '2026-12-03',
        breakMinutes: 0,
        lateNightBreakMinutes: 0,
        attendanceType: '午後半休',
        workLocationType: '出社',
        remarks: '',
      },
    ]

    state.records.value = records

    expect(state.workingDaysCount.value).toBe(2)
    expect(state.remoteDaysCount.value).toBe(1)
    expect(state.leaveDaysCount.value).toBe(2)
    expect(state.totalWorkingMinutes.value).toBe(720)
  })

  it('handleGlobalError は楽観的ロック競合時にトースト表示と最新データの再取得を行う', async () => {
    fetchMonthlyAttendancesMock.mockResolvedValue([])
    const { OptimisticLockError } = await import('../../api/apiClient')
    const { handleGlobalError, useAppState } = await import('../useAppState')
    const state = useAppState()

    state.selectedUserId.value = 1
    fetchMonthlyAttendancesMock.mockClear()

    handleGlobalError(new OptimisticLockError('他ユーザーにより更新済みです。'))

    expect(state.toastType.value).toBe('error')
    expect(state.toastMessage.value).toBe('他ユーザーにより更新済みです。')
    expect(fetchMonthlyAttendancesMock).toHaveBeenCalledTimes(1)
  })

  it('handleLogout でログインユーザー・一覧データ・表示年月やトースト等の状態が初期化される', async () => {
    vi.useFakeTimers()
    try {
      vi.setSystemTime(new Date(2026, 11, 10, 12, 0, 0))
      logoutMock.mockResolvedValue(undefined)
      const { useAppState } = await import('../useAppState')
      const state = useAppState()

      state.loggedInUser.value = adminUser
      state.users.value = [adminUser]
      state.selectedUserId.value = 1
      state.currentYear.value = 2025
      state.currentMonth.value = 5
      state.pendingSelectDate.value = '2025-05-10'
      state.loading.value = true
      state.showToast('通知メッセージ')

      await state.handleLogout()

      expect(logoutMock).toHaveBeenCalledTimes(1)
      expect(state.loggedInUser.value).toBeNull()
      expect(state.users.value).toEqual([])
      expect(state.selectedUserId.value).toBeNull()
      expect(state.records.value).toEqual([])
      expect(state.currentYear.value).toBe(2026)
      expect(state.currentMonth.value).toBe(12)
      expect(state.pendingSelectDate.value).toBeNull()
      expect(state.loading.value).toBe(false)
      expect(state.toastMessage.value).toBeNull()
    } finally {
      vi.useRealTimers()
    }
  })

  it('日付を跨いだ後に goToday を呼ぶと現在日時ベースで年月・当日が更新される', async () => {
    vi.useFakeTimers()
    try {
      vi.setSystemTime(new Date(2026, 11, 31, 23, 59, 0))
      const { useAppState, getTodayStr } = await import('../useAppState')
      const state = useAppState()

      expect(getTodayStr()).toBe('2026-12-31')
      expect(state.todayKey.value).toBe('2026-12-31')

      // 年・月をまたいで翌日へ時刻を進める
      vi.setSystemTime(new Date(2027, 0, 1, 0, 1, 0))
      state.goToday()

      expect(getTodayStr()).toBe('2027-01-01')
      expect(state.todayKey.value).toBe('2027-01-01')
      expect(state.pendingSelectDate.value).toBe('2027-01-01')
      expect(state.currentYear.value).toBe(2027)
      expect(state.currentMonth.value).toBe(1)
    } finally {
      vi.useRealTimers()
    }
  })

  it('loadMonth は古いリクエストの応答が遅れて返っても最新リクエストの結果を上書きしない', async () => {
    let resolveFirst!: (val: AttendanceRecord[]) => void
    let resolveSecond!: (val: AttendanceRecord[]) => void
    const firstPromise = new Promise<AttendanceRecord[]>((r) => {
      resolveFirst = r
    })
    const secondPromise = new Promise<AttendanceRecord[]>((r) => {
      resolveSecond = r
    })

    const { useAppState } = await import('../useAppState')
    const state = useAppState()
    state.selectedUserId.value = 1
    await Promise.resolve()
    fetchMonthlyAttendancesMock.mockReset()

    fetchMonthlyAttendancesMock
      .mockReturnValueOnce(firstPromise)
      .mockReturnValueOnce(secondPromise)

    const oldRecords: AttendanceRecord[] = [
      {
        id: 10,
        userId: 1,
        workDate: '2026-11-01',
        startTime: '09:00',
        endTime: '18:00',
        endDate: '2026-11-01',
        breakMinutes: 60,
        lateNightBreakMinutes: 0,
        attendanceType: '通常勤務',
        workLocationType: '出社',
        remarks: '11月',
      },
    ]
    const newRecords: AttendanceRecord[] = [
      {
        id: 20,
        userId: 1,
        workDate: '2026-12-01',
        startTime: '09:00',
        endTime: '18:00',
        endDate: '2026-12-01',
        breakMinutes: 60,
        lateNightBreakMinutes: 0,
        attendanceType: '通常勤務',
        workLocationType: '在宅',
        remarks: '12月',
      },
    ]

    const p1 = state.loadMonth()
    const p2 = state.loadMonth()

    // 2番目のリクエストが先に解決し、その後で1番目の古いリクエストが解決する
    resolveSecond(newRecords)
    await p2
    expect(state.records.value).toEqual(newRecords)
    expect(state.loading.value).toBe(false)

    resolveFirst(oldRecords)
    await p1
    expect(state.records.value).toEqual(newRecords)
    expect(state.loading.value).toBe(false)
  })

  it('withLoading は実行中の二重呼び出しをブロックする', async () => {
    const { useAppState } = await import('../useAppState')
    const state = useAppState()
    const saving = ref(false)
    let release!: () => void
    const fn = vi.fn(
      () =>
        new Promise<void>((r) => {
          release = r
        })
    )

    const p1 = state.withLoading(saving, fn)
    const p2 = state.withLoading(saving, fn)

    expect(saving.value).toBe(true)
    expect(state.isBusy.value).toBe(true)
    expect(fn).toHaveBeenCalledTimes(1)

    release()
    await Promise.all([p1, p2])
    expect(saving.value).toBe(false)
    expect(state.isBusy.value).toBe(false)
  })

  it('loadMonth 実行中は isBusy が true になり、完了後に false へ戻る', async () => {
    let resolveFetch!: (val: AttendanceRecord[]) => void
    const pending = new Promise<AttendanceRecord[]>((r) => {
      resolveFetch = r
    })

    fetchMonthlyAttendancesMock.mockResolvedValueOnce([])
    const { useAppState } = await import('../useAppState')
    const state = useAppState()
    state.selectedUserId.value = 1
    await nextTick()
    await vi.waitFor(() => {
      expect(fetchMonthlyAttendancesMock).toHaveBeenCalledTimes(1)
      expect(state.isBusy.value).toBe(false)
    })
    fetchMonthlyAttendancesMock.mockReset()
    fetchMonthlyAttendancesMock.mockReturnValueOnce(pending)

    expect(state.isBusy.value).toBe(false)
    const p = state.loadMonth()
    expect(state.isBusy.value).toBe(true)

    resolveFetch([])
    await p
    expect(state.isBusy.value).toBe(false)
  })
})
