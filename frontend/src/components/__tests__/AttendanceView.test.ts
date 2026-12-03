// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { computed, ref } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import AttendanceView from '../AttendanceView.vue'
import { OptimisticLockError } from '../../api/attendanceApi'
import type { AttendanceRecord, User } from '../../types/attendance'

const fetchMonthlyAttendancesMock = vi.fn()
const fetchUsersMock = vi.fn()
const saveAttendanceMock = vi.fn()
const deleteAttendanceMock = vi.fn()
const downloadAttendanceExcelMock = vi.fn()
const showToastMock = vi.fn()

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

const loggedInUserRef = ref<User | null>(adminUser)
const apiConnectedRef = ref(true)

vi.mock('../../api/attendanceApi', async () => {
  const actual = await vi.importActual<typeof import('../../api/attendanceApi')>(
    '../../api/attendanceApi'
  )
  return {
    ...actual,
    fetchMonthlyAttendances: (...args: unknown[]) => fetchMonthlyAttendancesMock(...args),
    fetchUsers: (...args: unknown[]) => fetchUsersMock(...args),
    saveAttendance: (...args: unknown[]) => saveAttendanceMock(...args),
    deleteAttendance: (...args: unknown[]) => deleteAttendanceMock(...args),
    downloadAttendanceExcel: (...args: unknown[]) => downloadAttendanceExcelMock(...args),
  }
})

vi.mock('../../composables/useAppState', () => ({
  todayStr: '2026-12-03',
  formatDate: (d: Date) => {
    const y = d.getFullYear()
    const m = String(d.getMonth() + 1).padStart(2, '0')
    const day = String(d.getDate()).padStart(2, '0')
    return `${y}-${m}-${day}`
  },
  useAppState: () => ({
    loggedInUser: loggedInUserRef,
    canViewAll: computed(() => Boolean(loggedInUserRef.value?.canViewAll)),
    apiConnected: apiConnectedRef,
    showToast: showToastMock,
    withLoading: async (flag: { value: boolean }, fn: () => Promise<void>) => {
      flag.value = true
      try {
        await fn()
      } finally {
        flag.value = false
      }
    },
  }),
}))

describe('AttendanceView.vue', () => {
  const existingRecord: AttendanceRecord = {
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
    remarks: '既存メモ',
    updatedAt: '2026-12-01T18:00:00',
  }

  beforeEach(() => {
    fetchMonthlyAttendancesMock.mockReset()
    fetchUsersMock.mockReset()
    saveAttendanceMock.mockReset()
    deleteAttendanceMock.mockReset()
    downloadAttendanceExcelMock.mockReset()
    showToastMock.mockReset()
    loggedInUserRef.value = adminUser
    apiConnectedRef.value = true
    fetchUsersMock.mockResolvedValue([adminUser])
    fetchMonthlyAttendancesMock.mockResolvedValue([existingRecord])
  })

  it('有給休暇・欠勤を選択すると在宅区分ボタンが無効化され、通常勤務に戻すと出社が再設定される', async () => {
    const wrapper = mount(AttendanceView)
    await flushPromises()

    const select = wrapper.find('#attendanceType')
    await select.setValue('有給休暇')
    await flushPromises()

    const locationButtons = wrapper.findAll('.seg-btn')
    expect(locationButtons.length).toBe(3)
    for (const btn of locationButtons) {
      expect((btn.element as HTMLButtonElement).disabled).toBe(true)
      expect(btn.classes()).not.toContain('active')
    }

    await select.setValue('通常勤務')
    await flushPromises()
    expect((locationButtons[0].element as HTMLButtonElement).disabled).toBe(false)
    expect(locationButtons[0].classes()).toContain('active')
  })

  it('未登録日をクリックして送信すると新規登録APIが呼ばれる', async () => {
    const createdRecord: AttendanceRecord = {
      id: 11,
      userId: 1,
      workDate: '2026-12-02',
      startTime: '09:00',
      endTime: '18:00',
      endDate: '2026-12-02',
      breakMinutes: 60,
      lateNightBreakMinutes: 0,
      attendanceType: '通常勤務',
      workLocationType: '出社',
      remarks: '',
      updatedAt: '2026-12-02T18:00:00',
    }
    saveAttendanceMock.mockResolvedValue([existingRecord, createdRecord])

    const wrapper = mount(AttendanceView)
    await flushPromises()

    const rows = wrapper.findAll('tr.timesheet-row')
    await rows[1].trigger('click')
    await flushPromises()

    expect(wrapper.find('button[type="submit"]').text()).toContain('登録する')
    expect(wrapper.find('button[aria-label="削除"]').exists()).toBe(false)

    await wrapper.find('form.entry-form').trigger('submit')
    await flushPromises()

    expect(saveAttendanceMock).toHaveBeenCalledWith(
      expect.objectContaining({
        id: undefined,
        userId: 1,
        workDate: '2026-12-02',
        attendanceType: '通常勤務',
        workLocationType: '出社',
      })
    )
    expect(showToastMock).toHaveBeenCalledWith('2026-12-02 の勤怠を登録しました')
  })

  it('登録済み行をクリックすると更新・削除モードになり、削除APIが呼ばれる', async () => {
    deleteAttendanceMock.mockResolvedValue([])

    const wrapper = mount(AttendanceView)
    await flushPromises()

    const rows = wrapper.findAll('tr.timesheet-row')
    await rows[0].trigger('click')
    await flushPromises()

    expect(wrapper.find('button[type="submit"]').text()).toContain('更新する')
    const deleteBtn = wrapper.find('button[aria-label="削除"]')
    expect(deleteBtn.exists()).toBe(true)

    await deleteBtn.trigger('click')
    await flushPromises()

    expect(deleteAttendanceMock).toHaveBeenCalledWith(10)
    expect(showToastMock).toHaveBeenCalledWith('2026-12-01 の勤怠を削除しました')
  })

  it('Excel出力ボタン押下で downloadAttendanceExcel が呼ばれる', async () => {
    downloadAttendanceExcelMock.mockResolvedValue(undefined)

    const wrapper = mount(AttendanceView)
    await flushPromises()

    await wrapper.find('button.export-btn').trigger('click')
    await flushPromises()

    const now = new Date()
    expect(downloadAttendanceExcelMock).toHaveBeenCalledWith(
      1,
      now.getFullYear(),
      now.getMonth() + 1
    )
    expect(showToastMock).toHaveBeenCalledWith(
      `${now.getFullYear()}年${String(now.getMonth() + 1).padStart(2, '0')}月の Excel を出力しました`
    )
  })

  it('前月・翌月ボタンで年月を切り替えるとローカルで月次勤怠を再取得する', async () => {
    const wrapper = mount(AttendanceView)
    await flushPromises()

    fetchMonthlyAttendancesMock.mockClear()
    await wrapper.find('button[aria-label="翌月"]').trigger('click')
    await flushPromises()

    expect(fetchMonthlyAttendancesMock).toHaveBeenCalledTimes(1)

    await wrapper.find('button[aria-label="前月"]').trigger('click')
    await flushPromises()

    expect(fetchMonthlyAttendancesMock).toHaveBeenCalledTimes(2)
  })

  it('保存時に楽観的ロック競合（409）が起きた場合はトースト通知して最新データを再取得する', async () => {
    saveAttendanceMock.mockRejectedValue(new OptimisticLockError('他ユーザーにより更新済みです。'))

    const wrapper = mount(AttendanceView)
    await flushPromises()

    fetchMonthlyAttendancesMock.mockClear()
    await wrapper.find('form.entry-form').trigger('submit')
    await flushPromises()

    expect(showToastMock).toHaveBeenCalledWith('他ユーザーにより更新済みです。', 'error')
    expect(fetchMonthlyAttendancesMock).toHaveBeenCalledTimes(1)
  })
})
