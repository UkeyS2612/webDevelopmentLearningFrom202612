<script setup lang="ts">
/**
 * 月次勤務表のメイン画面コンポーネント（コンテナ役）。
 * 状態管理・API 通信・フォーム操作ロジックをここに集約し、
 * 描画とスタイルは AttendanceKpiCards / AttendanceTable / AttendanceForm の 3 つの子コンポーネントへ委譲する。
 */
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  deleteAttendance,
  downloadAttendanceExcel,
  saveAttendance,
} from '../../api/attendanceApi'
import { formatDate, todayStr, useAppState } from '../../composables/useAppState'
import {
  calcWorkingMinutes,
  normalizeTime,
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

const form = reactive<AttendanceFormState>({
  id: undefined,
  userId: 0,
  workDate: todayStr,
  startTime: '09:00',
  endTime: '18:00',
  endDate: todayStr,
  breakMinutes: 60,
  lateNightBreakMinutes: 0,
  attendanceType: '通常勤務',
  workLocationType: '出社',
  remarks: '',
  updatedAt: undefined,
})

/** 指定日付文字列（YYYY-MM-DD）に日数を加算した日付文字列を返す（翌日退勤の計算用） */
function addDays(dateStr: string, days: number): string {
  const d = new Date(`${dateStr}T00:00:00`)
  d.setDate(d.getDate() + days)
  return formatDate(d)
}

/** 取得済みレコードを勤務日（YYYY-MM-DD）キーの Map に変換して O(1) で引けるようにする */
const recordMap = computed(() => {
  const map = new Map<string, AttendanceRecord>()
  for (const r of records.value) {
    map.set(r.workDate, r)
  }
  return map
})

// 月次データ再取得後、予約されていた日付（なければ現在選択中の日付）でフォームを同期する。
// pendingSelectDate 自体の変化で発火すると API 応答完了前の古い records で消費されてしまうため、
// records の変化のみを監視する。
watch(
  records,
  () => {
    const target = pendingSelectDate.value || form.workDate || todayStr
    pendingSelectDate.value = null
    selectDate(target)
  },
  { immediate: true }
)

// 対象社員を切り替えたときは現在選択中の日付（なければ今日）を引き継いでフォームを更新
watch(selectedUserId, (newId, oldId) => {
  if (newId !== null && oldId !== null && newId !== oldId) {
    pendingSelectDate.value = form.workDate || todayStr
  }
})

// 初回マウント時は、すでに取得済みまたは初期状態のレコードから当日分のフォームを初期表示する
onMounted(() => {
  selectDate(form.workDate || todayStr)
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
      isToday: dateStr === todayStr,
      record: rec,
      workingMinutes: rec ? calcWorkingMinutes(rec) : null,
    })
  }
  return rows
})

/** フォーム入力値からリアルタイムで算出する実働時間（分） */
const formWorkingMinutes = computed(() => calcWorkingMinutes(form))
/** 終了日付が勤務日翌日以降（深夜・日跨ぎ退勤）か */
const isNextDayEnd = computed(() => Boolean(form.endDate && form.endDate > form.workDate))
/** 有給休暇・欠勤のときは勤務場所区分を選択不可にする */
const isLocationDisabled = computed(
  () => form.attendanceType === '有給休暇' || form.attendanceType === '欠勤'
)

// 勤怠区分の変更に応じて勤務場所区分を自動調整する
// （有給休暇・欠勤時は null にクリアし、勤務系区分に戻した際はデフォルトの「出社」を復元する）
watch(
  () => form.attendanceType,
  (type) => {
    if (type === '有給休暇' || type === '欠勤') {
      form.workLocationType = null
    } else if (!form.workLocationType) {
      form.workLocationType = '出社'
    }
  }
)

/** 指定した勤務日のデータをフォームへ読み込む（未登録日の場合は初期値をセット） */
function selectDate(dateStr: string) {
  const existing = recordMap.value.get(dateStr)
  if (existing) {
    form.id = existing.id
    form.userId = existing.userId
    form.workDate = existing.workDate
    form.startTime = normalizeTime(existing.startTime)
    form.endTime = normalizeTime(existing.endTime)
    form.endDate = existing.endDate || existing.workDate
    form.breakMinutes = existing.breakMinutes ?? 60
    form.lateNightBreakMinutes = existing.lateNightBreakMinutes ?? 0
    form.attendanceType = existing.attendanceType
    form.workLocationType = existing.workLocationType
    form.remarks = existing.remarks ?? ''
    form.updatedAt = existing.updatedAt
  } else {
    form.id = undefined
    form.userId = selectedUserId.value ?? 0
    form.workDate = dateStr
    form.startTime = '09:00'
    form.endTime = '18:00'
    form.endDate = dateStr
    form.breakMinutes = 60
    form.lateNightBreakMinutes = 0
    form.attendanceType = '通常勤務'
    form.workLocationType = '出社'
    form.remarks = ''
    form.updatedAt = undefined
  }
}

/** フォームの勤務日入力が別月に変わった場合、表示年月も切り替えてデータ再取得後に日付を選択する */
function onWorkDateInput(newDate: string) {
  if (!newDate) return
  const [y, m] = newDate.split('-').map(Number)
  if (y && m && (y !== currentYear.value || m !== currentMonth.value)) {
    pendingSelectDate.value = newDate
    currentYear.value = y
    currentMonth.value = m
  } else {
    selectDate(newDate)
  }
}

/** 「翌日退勤」ボタン押下時に終了日付を勤務日の翌日／同日でトグルする */
function toggleNextDayEnd() {
  if (!form.workDate) return
  form.endDate = isNextDayEnd.value ? form.workDate : addDays(form.workDate, 1)
}

/** クイック入力プリセット（通常出社 / 在宅勤務 / 有給休暇）をフォームに適用する */
function applyPreset(preset: 'office' | 'remote' | 'paid') {
  if (preset === 'office') {
    form.startTime = '09:00'
    form.endTime = '18:00'
    form.endDate = form.workDate
    form.breakMinutes = 60
    form.lateNightBreakMinutes = 0
    form.attendanceType = '通常勤務'
    form.workLocationType = '出社'
  } else if (preset === 'remote') {
    form.startTime = '09:00'
    form.endTime = '18:00'
    form.endDate = form.workDate
    form.breakMinutes = 60
    form.lateNightBreakMinutes = 0
    form.attendanceType = '通常勤務'
    form.workLocationType = '在宅'
  } else {
    form.startTime = ''
    form.endTime = ''
    form.endDate = form.workDate
    form.breakMinutes = 0
    form.lateNightBreakMinutes = 0
    form.attendanceType = '有給休暇'
    form.workLocationType = null
  }
}

/** 勤怠フォームを保存し、返却された最新月次一覧で画面を即座に更新する（1往復で完結） */
async function handleSave() {
  if (!form.workDate || selectedUserId.value === null) return
  const wasUpdate = Boolean(form.id)
  const targetDate = form.workDate
  pendingSelectDate.value = targetDate
  await withLoading(saving, async () => {
    records.value = await saveAttendance({ ...form, userId: selectedUserId.value! })
    apiConnected.value = true
    pendingSelectDate.value = null
    // 返却された最新一覧から新しい id と updatedAt をフォームへ詰め直し、連続更新時の楽観的ロック競合（409）を防ぐ
    selectDate(targetDate)
    showToast(`${targetDate} の勤怠を${wasUpdate ? '更新' : '登録'}しました`)
  })
}

/** 表示中の勤怠レコードを削除し、返却された最新月次一覧で画面を即座に更新する（1往復で完結） */
async function handleDelete() {
  if (!form.id) return
  const targetDate = form.workDate
  pendingSelectDate.value = targetDate
  await withLoading(saving, async () => {
    records.value = await deleteAttendance(form.id!)
    apiConnected.value = true
    pendingSelectDate.value = null
    // 削除後の一覧を元にフォームを未登録日の初期状態へリセットする
    selectDate(targetDate)
    showToast(`${targetDate} の勤怠を削除しました`)
  })
}

/** 選択日付をフォームヘッダー表示用の「YYYY年M月D日 (曜)」形式へ整形する */
function selectedDateLabel(dateStr: string): string {
  if (!dateStr) return ''
  const d = new Date(`${dateStr}T00:00:00`)
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日 (${WEEKDAYS[d.getDay()]})`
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
        :selected-work-date="form.workDate"
        :loading="loading"
        :exporting="exporting"
        :export-disabled="selectedUserId === null"
        @select-date="selectDate"
        @export-excel="handleExportExcel"
      />

      <AttendanceForm
        :form="form"
        :date-label="selectedDateLabel(form.workDate)"
        :form-working-minutes="formWorkingMinutes"
        :is-next-day-end="isNextDayEnd"
        :is-location-disabled="isLocationDisabled"
        :saving="saving"
        @work-date-input="onWorkDateInput"
        @toggle-next-day-end="toggleNextDayEnd"
        @apply-preset="applyPreset"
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
