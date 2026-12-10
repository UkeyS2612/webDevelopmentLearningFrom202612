<script setup lang="ts">
/**
 * 月次勤務表のメイン画面コンポーネント（コンテナ役）。
 * 選択日の管理・API 通信（保存・削除・Excel 出力）をここに集約し、
 * 描画およびフォーム内部の入力状態・補助ロジックは
 * AttendanceKpiCards / AttendanceTable / AttendanceForm の 3 つの子コンポーネントへ委譲する。
 */
import { computed, ref, watch } from 'vue'
import {
  deleteAttendance,
  downloadAttendanceExcel,
  saveAttendance,
} from '../../api/attendanceApi'
import { formatDate, getTodayStr, useAppState } from '../../composables/useAppState'
import {
  calcWorkingMinutes,
  type AttendanceFormState,
  type AttendanceRecord,
} from '../../types/attendance'
import AttendanceForm from './AttendanceForm.vue'
import AttendanceKpiCards from './AttendanceKpiCards.vue'
import AttendanceTable, { type DayRow } from './AttendanceTable.vue'

// --- グローバル共有状態（useAppState から取得） ---
// 月次データの初期取得は、ルーター（ensureAuthChecked）と useAppState.ts 末尾の watch によって
// 自動実行されるため、本画面の onMounted では API を叩かず共有状態の records をそのまま参照する。
const {
  currentYear,
  currentMonth,
  todayKey,
  selectedUserId,
  records,
  loading,
  apiConnected,
  pendingSelectDate,
  workingDaysCount,
  totalWorkingMinutes,
  remoteDaysCount,
  leaveDaysCount,
  showToast,
  withLoading,
} = useAppState()

// --- この画面ローカルの状態 ---
const saving = ref(false)
const exporting = ref(false)
const selectedWorkDate = ref(getTodayStr())

/** 選択中の社員・年月の勤怠データを Excel (.xlsx) としてダウンロードする */
async function handleExportExcel() {
  if (selectedUserId.value === null) return
  await withLoading(exporting, async () => {
    await downloadAttendanceExcel(
      selectedUserId.value!,
      currentYear.value,
      currentMonth.value
    )
    showToast(`${currentYear.value}年${String(currentMonth.value).padStart(2, '0')}月の Excel を出力しました`)
  })
}

/** 取得済みレコードを勤務日（YYYY-MM-DD）キーの Map に変換して O(1) で引けるようにする */
const recordMap = computed(() => {
  const map = new Map<string, AttendanceRecord>()
  for (const r of records.value) {
    map.set(r.workDate, r)
  }
  return map
})

/** 選択中の勤務日に該当する保存済みレコード（未登録日の場合は null） */
const selectedRecord = computed<AttendanceRecord | null>(
  () => recordMap.value.get(selectedWorkDate.value) ?? null
)

// 月次データ再取得後、予約されていた日付があれば選択日を同期する。
// pendingSelectDate 自体の変化で発火すると API 応答完了前の古い records で消費されてしまうため、
// records の変化のみを監視する。
watch(
  records,
  () => {
    if (pendingSelectDate.value) {
      selectedWorkDate.value = pendingSelectDate.value
      pendingSelectDate.value = null
    }
  },
  { immediate: true }
)

// 対象社員を切り替えたときは現在選択中の日付（なければ今日）を引き継いで同期を予約する
watch(selectedUserId, (newId, oldId) => {
  if (newId !== null && oldId !== null && newId !== oldId) {
    pendingSelectDate.value = selectedWorkDate.value || getTodayStr()
  }
})

const WEEKDAYS = ['日', '月', '火', '水', '木', '金', '土']

/** 対象月の1日〜末日までの全日付行データ（未登録日も含む）を生成する */
const monthRows = computed<DayRow[]>(() => {
  const daysInMonth = new Date(currentYear.value, currentMonth.value, 0).getDate()
  const rows: DayRow[] = []

  for (let d = 1; d <= daysInMonth; d++) {
    const dateObj = new Date(currentYear.value, currentMonth.value - 1, d)
    const dateStr = formatDate(dateObj)
    const rec = recordMap.value.get(dateStr) ?? null
    rows.push({
      dateStr,
      day: d,
      weekday: WEEKDAYS[dateObj.getDay()],
      weekdayIndex: dateObj.getDay(),
      isToday: dateStr === todayKey.value,
      record: rec,
      workingMinutes: rec ? calcWorkingMinutes(rec) : null,
    })
  }
  return rows
})

/** 勤務日を選択する。別月の日付が指定された場合は表示年月も切り替えて再取得後に同期する */
function selectDate(dateStr: string) {
  if (!dateStr) return
  const [y, m] = dateStr.split('-').map(Number)
  if (y && m && (y !== currentYear.value || m !== currentMonth.value)) {
    pendingSelectDate.value = dateStr
    currentYear.value = y
    currentMonth.value = m
  } else {
    selectedWorkDate.value = dateStr
  }
}

/** 勤怠フォームを保存し、返却された最新月次一覧で画面を即座に更新する（1往復で完結） */
async function handleSave(formData: AttendanceFormState) {
  if (!formData.workDate || selectedUserId.value === null) return
  const wasUpdate = Boolean(formData.id)
  const targetDate = formData.workDate
  pendingSelectDate.value = targetDate
  await withLoading(saving, async () => {
    records.value = await saveAttendance({ ...formData, userId: selectedUserId.value! })
    apiConnected.value = true
    pendingSelectDate.value = null
    selectedWorkDate.value = targetDate
    showToast(`${targetDate} の勤怠を${wasUpdate ? '更新' : '登録'}しました`)
  })
}

/** 表示中の勤怠レコードを削除し、返却された最新月次一覧で画面を即座に更新する（1往復で完結） */
async function handleDelete(id: number, workDate: string) {
  pendingSelectDate.value = workDate
  await withLoading(saving, async () => {
    records.value = await deleteAttendance(id)
    apiConnected.value = true
    pendingSelectDate.value = null
    selectedWorkDate.value = workDate
    showToast(`${workDate} の勤怠を削除しました`)
  })
}
</script>

<template>
  <div>
    <AttendanceKpiCards
      :working-days-count="workingDaysCount"
      :total-working-minutes="totalWorkingMinutes"
      :remote-days-count="remoteDaysCount"
      :leave-days-count="leaveDaysCount"
    />

    <main class="workspace">
      <AttendanceTable
        :rows="monthRows"
        :selected-work-date="selectedWorkDate"
        :loading="loading"
        :exporting="exporting"
        :export-disabled="selectedUserId === null"
        @select-date="selectDate"
        @export-excel="handleExportExcel"
      />

      <AttendanceForm
        :work-date="selectedWorkDate"
        :record="selectedRecord"
        :user-id="selectedUserId"
        :saving="saving"
        @select-date="selectDate"
        @save="handleSave"
        @delete="handleDelete"
      />
    </main>
  </div>
</template>

<style scoped>
/* Main Workspace */
.workspace {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 390px;
  gap: 20px;
  align-items: start;
}

@media (max-width: 1040px) {
  .workspace {
    grid-template-columns: 1fr;
  }
}
</style>
