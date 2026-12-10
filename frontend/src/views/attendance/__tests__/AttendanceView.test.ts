// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { computed, ref } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import AttendanceView from '../AttendanceView.vue'
import type { AttendanceRecord } from '../../../types/attendance'

const saveAttendanceMock = vi.fn()
const deleteAttendanceMock = vi.fn()
const downloadAttendanceExcelMock = vi.fn()
const showToastMock = vi.fn()

const currentYearRef = ref(2026)
const currentMonthRef = ref(12)
const selectedUserIdRef = ref<number | null>(1)
const recordsRef = ref<AttendanceRecord[]>([])
const loadingRef = ref(false)
const apiConnectedRef = ref(true)
const pendingSelectDateRef = ref<string | null>(null)

vi.mock('../../../api/attendanceApi', () => ({
  saveAttendance: (...args: unknown[]) => saveAttendanceMock(...args),
  deleteAttendance: (...args: unknown[]) => deleteAttendanceMock(...args),
  downloadAttendanceExcel: (...args: unknown[]) => downloadAttendanceExcelMock(...args),
}))

vi.mock('../../../composables/useAppState', () => ({
  getTodayStr: () => '2026-12-03',
  formatDate: (d: Date) => {
    const y = d.getFullYear()
    const m = String(d.getMonth() + 1).padStart(2, '0')
    const day = String(d.getDate()).padStart(2, '0')
    return `${y}-${m}-${day}`
  },
  useAppState: () => ({
    currentYear: currentYearRef,
    currentMonth: currentMonthRef,
    todayKey: ref('2026-12-03'),
    selectedUserId: selectedUserIdRef,
    records: recordsRef,
    loading: loadingRef,
    apiConnected: apiConnectedRef,
    pendingSelectDate: pendingSelectDateRef,
    workingDaysCount: computed(() => recordsRef.value.length),
    totalWorkingMinutes: computed(() => 480),
    remoteDaysCount: computed(() => 0),
    leaveDaysCount: computed(() => 0),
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
    saveAttendanceMock.mockReset()
    deleteAttendanceMock.mockReset()
    downloadAttendanceExcelMock.mockReset()
    showToastMock.mockReset()
    currentYearRef.value = 2026
    currentMonthRef.value = 12
    selectedUserIdRef.value = 1
    recordsRef.value = [existingRecord]
    pendingSelectDateRef.value = null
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

    expect(downloadAttendanceExcelMock).toHaveBeenCalledWith(1, 2026, 12)
    expect(showToastMock).toHaveBeenCalledWith('2026年12月の Excel を出力しました')
  })

  it('データがないユーザーからデータがあるユーザーへ切り替えると更新ボタンに切り替わる', async () => {
    recordsRef.value = []
    const wrapper = mount(AttendanceView)
    await flushPromises()

    expect(wrapper.find('button[type="submit"]').text()).toContain('登録する')

    // 社員を切り替える（API 応答前のタイミングを経由する）
    selectedUserIdRef.value = 2
    await flushPromises()

    // 切り替え先ユーザーの勤怠データが到着
    recordsRef.value = [
      {
        ...existingRecord,
        id: 20,
        userId: 2,
        workDate: '2026-12-03',
      },
    ]
    await flushPromises()

    expect(wrapper.find('button[type="submit"]').text()).toContain('更新する')
    expect(wrapper.find('button[aria-label="削除"]').exists()).toBe(true)
  })
})
