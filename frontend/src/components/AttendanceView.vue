<script setup lang="ts">
/**
 * 月次勤務表のメイン画面コンポーネント。
 * 左側に月次勤務表一覧・サマリー KPI、右側に選択日の登録・編集・削除フォームを表示する。
 */
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  Building2,
  Calendar,
  ChevronLeft,
  ChevronRight,
  Clock,
  FileSpreadsheet,
  Home,
  Laptop,
  MapPin,
  Moon,
  Save,
  Sparkles,
  Trash2,
  User as UserIcon,
} from 'lucide-vue-next'
import {
  OptimisticLockError,
  deleteAttendance,
  downloadAttendanceExcel,
  fetchMonthlyAttendances,
  fetchUsers,
  saveAttendance,
} from '../api/attendanceApi'
import { ERROR_MESSAGES } from '../constants/errorMessages'
import { formatDate, todayStr, useAppState } from '../composables/useAppState'
import {
  ATTENDANCE_TYPES,
  WORK_LOCATION_TYPES,
  calcWorkingMinutes,
  formatMinutesAsHours,
  normalizeTime,
  type AttendanceFormState,
  type AttendanceRecord,
  type AttendanceType,
  type User,
  type WorkLocationType,
} from '../types/attendance'

// --- 認証・共通UIのみグローバル状態から取得 ---
const {
  loggedInUser,
  canViewAll,
  apiConnected,
  showToast,
  withLoading,
} = useAppState()

// --- 勤怠画面ローカル状態 ---
const today = new Date()
const currentYear = ref(today.getFullYear())
const currentMonth = ref(today.getMonth() + 1)
const users = ref<User[]>([])
const selectedUserId = ref<number | null>(loggedInUser.value?.id ?? null)
const records = ref<AttendanceRecord[]>([])
const loading = ref(false)
const pendingSelectDate = ref<string | null>(todayStr)

// --- 月次サマリー集計（ローカル） ---
const workingDaysCount = computed(() =>
  records.value.filter(
    (r) => r.attendanceType !== '欠勤' && r.attendanceType !== '有給休暇'
  ).length
)

const totalWorkingMinutes = computed(() =>
  records.value.reduce((sum, r) => sum + (calcWorkingMinutes(r) ?? 0), 0)
)

const remoteDaysCount = computed(() =>
  records.value.filter(
    (r) => r.workLocationType === '在宅' && r.attendanceType !== '有給休暇'
  ).length
)

const leaveDaysCount = computed(() =>
  records.value.filter((r) =>
    ['有給休暇', '午前半休', '午後半休'].includes(r.attendanceType)
  ).length
)

/** API 取得時の接続状態更新とエラー通知を共通化する */
async function fetchWithApiStatus(
  fn: () => Promise<void>,
  fallbackMessage: string,
  onError?: () => void
) {
  try {
    await fn()
    apiConnected.value = true
  } catch (err) {
    apiConnected.value = false
    onError?.()
    showToast(err instanceof Error ? err.message : fallbackMessage, 'error')
  }
}

/** 選択中の社員・年月の勤怠データを API から再取得する */
async function loadMonth() {
  if (selectedUserId.value === null) return
  const userId = selectedUserId.value
  await withLoading(loading, () =>
    fetchWithApiStatus(
      async () => {
        records.value = await fetchMonthlyAttendances(
          userId,
          currentYear.value,
          currentMonth.value
        )
      },
      ERROR_MESSAGES.FETCH_ATTENDANCES_FAILED,
      () => {
        records.value = []
        pendingSelectDate.value = null
      }
    )
  )
}

function prevMonth() {
  if (currentMonth.value === 1) {
    currentYear.value -= 1
    currentMonth.value = 12
  } else {
    currentMonth.value -= 1
  }
}

function nextMonth() {
  if (currentMonth.value === 12) {
    currentYear.value += 1
    currentMonth.value = 1
  } else {
    currentMonth.value += 1
  }
}

function goToday() {
  const targetYear = today.getFullYear()
  const targetMonth = today.getMonth() + 1
  pendingSelectDate.value = todayStr
  if (currentYear.value !== targetYear || currentMonth.value !== targetMonth) {
    currentYear.value = targetYear
    currentMonth.value = targetMonth
  }
}

// 年・月・対象社員のいずれかが変更されたら自動的に月次勤怠を再取得する
watch(
  [currentYear, currentMonth, selectedUserId],
  ([, , newUserId]) => {
    if (newUserId === null) return
    void loadMonth()
  },
  { immediate: true }
)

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

// 月次データ再取得後、予約されていた日付があればフォームに反映する
watch(
  [records, pendingSelectDate],
  ([, target]) => {
    if (target) {
      pendingSelectDate.value = null
      selectDate(target)
    }
  },
  { immediate: true }
)

// 対象社員を切り替えたときは現在選択中の日付（なければ今日）を引き継いでフォームを更新
watch(selectedUserId, (newId, oldId) => {
  if (newId !== null && oldId !== null && newId !== oldId) {
    pendingSelectDate.value = form.workDate || todayStr
  }
})

onMounted(async () => {
  selectDate(form.workDate || todayStr)
  if (!canViewAll.value) return
  await fetchWithApiStatus(async () => {
    users.value = await fetchUsers()
    if (
      users.value.length > 0 &&
      (!selectedUserId.value || !users.value.some((u) => u.id === selectedUserId.value))
    ) {
      selectedUserId.value = users.value[0].id
    }
  }, ERROR_MESSAGES.FETCH_USERS_FAILED)
})

interface DayRow {
  dateStr: string
  day: number
  weekday: string
  weekdayIndex: number
  isToday: boolean
  record: AttendanceRecord | null
  workingMinutes: number | null
}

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

const formWorkingMinutes = computed(() => calcWorkingMinutes(form))
const isNextDayEnd = computed(() => Boolean(form.endDate && form.endDate > form.workDate))
const isLocationDisabled = computed(
  () => form.attendanceType === '有給休暇' || form.attendanceType === '欠勤'
)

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

/** 保存・削除の共通処理（ローディング制御・409競合時の再取得・フォーム反映） */
async function runAttendanceMutation(
  targetDate: string,
  fn: () => Promise<AttendanceRecord[]>,
  successMessage: string
) {
  pendingSelectDate.value = targetDate
  await withLoading(saving, async () => {
    try {
      records.value = await fn()
      apiConnected.value = true
      pendingSelectDate.value = null
      selectDate(targetDate)
      showToast(successMessage)
    } catch (err) {
      if (err instanceof OptimisticLockError) {
        showToast(err.message, 'error')
        void loadMonth()
        return
      }
      throw err
    }
  })
}

/** 勤怠フォームを保存し、返却された最新月次一覧で画面を即座に更新する（1往復で完結） */
async function handleSave() {
  if (!form.workDate || selectedUserId.value === null) return
  const wasUpdate = Boolean(form.id)
  const targetDate = form.workDate
  await runAttendanceMutation(
    targetDate,
    () => saveAttendance({ ...form, userId: selectedUserId.value! }),
    `${targetDate} の勤怠を${wasUpdate ? '更新' : '登録'}しました`
  )
}

/** 表示中の勤怠レコードを削除し、返却された最新月次一覧で画面を即座に更新する（1往復で完結） */
async function handleDelete() {
  if (!form.id) return
  const targetDate = form.workDate
  await runAttendanceMutation(
    targetDate,
    () => deleteAttendance(form.id!),
    `${targetDate} の勤怠を削除しました`
  )
}

function attendanceBadgeClass(type: AttendanceType): string {
  switch (type) {
    case '通常勤務':
      return 'badge-indigo'
    case '有給休暇':
      return 'badge-emerald'
    case '午前半休':
    case '午後半休':
      return 'badge-amber'
    case '休日出勤':
      return 'badge-violet'
    case '欠勤':
      return 'badge-rose'
  }
}

function locationBadgeClass(type: WorkLocationType): string {
  switch (type) {
    case '出社':
      return 'loc-office'
    case '在宅':
      return 'loc-remote'
    case '外出':
      return 'loc-out'
  }
}

function selectedDateLabel(dateStr: string): string {
  if (!dateStr) return ''
  const d = new Date(`${dateStr}T00:00:00`)
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日 (${WEEKDAYS[d.getDay()]})`
}
</script>

<template>
  <div>
    <!-- Month & User Switcher Toolbar -->
    <section class="attendance-toolbar">
      <div class="month-switcher">
        <button class="icon-btn" type="button" @click="prevMonth" aria-label="前月">
          <ChevronLeft :size="18" />
        </button>
        <span class="month-label mono">{{ currentYear }}年 {{ String(currentMonth).padStart(2, '0') }}月</span>
        <button class="icon-btn" type="button" @click="nextMonth" aria-label="翌月">
          <ChevronRight :size="18" />
        </button>
      </div>

      <button class="today-btn" type="button" @click="goToday">
        <Calendar :size="15" />
        <span>今日</span>
      </button>

      <div v-if="canViewAll" class="user-switcher">
        <UserIcon :size="15" class="user-switcher-icon" />
        <select
          v-model="selectedUserId"
          class="user-select"
          aria-label="ユーザー切り替え"
          :disabled="users.length === 0"
        >
          <option v-for="u in users" :key="u.id" :value="u.id">
            {{ u.name }}
          </option>
        </select>
      </div>
      <div v-else-if="loggedInUser" class="user-readonly-pill" title="一般権限のため本人のみ表示">
        <UserIcon :size="15" class="user-switcher-icon" />
        <span>{{ loggedInUser.name }}</span>
      </div>
    </section>

    <!-- KPI Cards -->
    <section class="kpi-grid">
      <div class="kpi-card">
        <div class="kpi-icon kpi-indigo">
          <Calendar :size="18" />
        </div>
        <div>
          <div class="kpi-label">出勤日数</div>
          <div class="kpi-value mono">{{ workingDaysCount }}<span class="kpi-unit">日</span></div>
        </div>
      </div>

      <div class="kpi-card">
        <div class="kpi-icon kpi-sky">
          <Clock :size="18" />
        </div>
        <div>
          <div class="kpi-label">総実働時間</div>
          <div class="kpi-value mono">{{ formatMinutesAsHours(totalWorkingMinutes) }}</div>
        </div>
      </div>

      <div class="kpi-card">
        <div class="kpi-icon kpi-emerald">
          <Home :size="18" />
        </div>
        <div>
          <div class="kpi-label">在宅勤務</div>
          <div class="kpi-value mono">{{ remoteDaysCount }}<span class="kpi-unit">日</span></div>
        </div>
      </div>

      <div class="kpi-card">
        <div class="kpi-icon kpi-amber">
          <Sparkles :size="18" />
        </div>
        <div>
          <div class="kpi-label">休暇・半休</div>
          <div class="kpi-value mono">{{ leaveDaysCount }}<span class="kpi-unit">日</span></div>
        </div>
      </div>
    </section>

    <!-- Main Content -->
    <main class="workspace">
      <section class="card table-card">
        <div class="card-header">
          <div>
            <h2>月次勤務表</h2>
            <p class="card-desc">行をクリックすると右側のフォームで編集できます</p>
          </div>
          <div class="card-header-actions">
            <span v-if="loading" class="loading-tag">読み込み中...</span>
            <button
              class="export-btn"
              type="button"
              :disabled="exporting || selectedUserId === null"
              @click="handleExportExcel"
            >
              <FileSpreadsheet :size="15" />
              <span>{{ exporting ? '出力中...' : 'Excel出力' }}</span>
            </button>
          </div>
        </div>

        <div class="table-wrap">
          <table class="timesheet-table">
            <thead>
              <tr>
                <th>日付</th>
                <th>勤怠区分</th>
                <th>在宅区分</th>
                <th>勤務時間</th>
                <th>休憩 / 深夜</th>
                <th class="text-right">実働</th>
                <th>備考</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="row in monthRows"
                :key="row.dateStr"
                class="timesheet-row"
                :class="{
                  'is-selected': form.workDate === row.dateStr,
                  'is-sat': row.weekdayIndex === 6,
                  'is-sun': row.weekdayIndex === 0,
                  'is-today': row.isToday,
                }"
                @click="selectDate(row.dateStr)"
              >
                <td class="date-cell mono">
                  <div class="date-cell-inner">
                    <span class="day-num">{{ String(row.day).padStart(2, '0') }}</span>
                    <span class="weekday-pill">({{ row.weekday }})</span>
                    <span v-if="row.isToday" class="today-dot" title="今日" />
                  </div>
                </td>

                <td>
                  <span
                    v-if="row.record"
                    class="badge"
                    :class="attendanceBadgeClass(row.record.attendanceType)"
                  >
                    {{ row.record.attendanceType }}
                  </span>
                  <span v-else class="empty-dash">—</span>
                </td>

                <td>
                  <span
                    v-if="row.record && row.record.workLocationType"
                    class="loc-badge"
                    :class="locationBadgeClass(row.record.workLocationType)"
                  >
                    <Building2 v-if="row.record.workLocationType === '出社'" :size="12" />
                    <Home v-else-if="row.record.workLocationType === '在宅'" :size="12" />
                    <MapPin v-else :size="12" />
                    {{ row.record.workLocationType }}
                  </span>
                  <span v-else class="empty-dash">—</span>
                </td>

                <td class="mono time-cell">
                  <template v-if="row.record && row.record.startTime && row.record.endTime">
                    <span>{{ normalizeTime(row.record.startTime) }}</span>
                    <span class="time-sep">–</span>
                    <span>{{ normalizeTime(row.record.endTime) }}</span>
                    <span
                      v-if="row.record.endDate && row.record.endDate > row.record.workDate"
                      class="next-day-badge"
                    >
                      +1日
                    </span>
                  </template>
                  <span v-else class="empty-dash">—</span>
                </td>

                <td class="mono break-cell">
                  <template v-if="row.record">
                    <span>{{ row.record.breakMinutes }}m</span>
                    <span v-if="row.record.lateNightBreakMinutes > 0" class="night-break">
                      / 深夜 {{ row.record.lateNightBreakMinutes }}m
                    </span>
                  </template>
                  <span v-else class="empty-dash">—</span>
                </td>

                <td class="mono text-right hours-cell">
                  {{ formatMinutesAsHours(row.workingMinutes) }}
                </td>

                <td class="remarks-cell" :title="row.record?.remarks || ''">
                  {{ row.record?.remarks || '' }}
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <aside class="card form-card">
        <div class="form-header">
          <div>
            <span class="form-eyebrow">{{ form.id ? '勤怠を編集' : '新規入力' }}</span>
            <h2>{{ selectedDateLabel(form.workDate) }}</h2>
          </div>
          <span v-if="form.id" class="saved-chip">登録済</span>
        </div>

        <div class="preset-bar">
          <button type="button" class="preset-btn" @click="applyPreset('office')">
            <Building2 :size="13" /> 定時 (出社)
          </button>
          <button type="button" class="preset-btn" @click="applyPreset('remote')">
            <Laptop :size="13" /> 定時 (在宅)
          </button>
          <button type="button" class="preset-btn" @click="applyPreset('paid')">
            <Sparkles :size="13" /> 有給休暇
          </button>
        </div>

        <form class="entry-form" @submit.prevent="handleSave">
          <div class="field">
            <label for="workDate">日付選択</label>
            <input
              id="workDate"
              type="date"
              :value="form.workDate"
              @input="onWorkDateInput(($event.target as HTMLInputElement).value)"
              required
            />
          </div>

          <div class="field-row">
            <div class="field">
              <label for="startTime">開始時刻</label>
              <input id="startTime" v-model="form.startTime" type="time" />
            </div>
            <div class="field">
              <label for="endTime">終了時刻</label>
              <input id="endTime" v-model="form.endTime" type="time" />
            </div>
          </div>

          <div class="field">
            <div class="label-row">
              <label for="endDate">終了日付</label>
              <button
                type="button"
                class="mini-toggle"
                :class="{ active: isNextDayEnd }"
                @click="toggleNextDayEnd"
              >
                +翌日退勤
              </button>
            </div>
            <input id="endDate" v-model="form.endDate" type="date" :min="form.workDate" />
          </div>

          <div class="field-row">
            <div class="field">
              <label for="breakMinutes">休憩時間 (分)</label>
              <input
                id="breakMinutes"
                v-model.number="form.breakMinutes"
                type="number"
                min="0"
                step="15"
              />
            </div>
            <div class="field">
              <label for="lateNightBreakMinutes">
                <Moon :size="12" class="inline-icon" /> 深夜休憩 (分)
              </label>
              <input
                id="lateNightBreakMinutes"
                v-model.number="form.lateNightBreakMinutes"
                type="number"
                min="0"
                step="15"
              />
            </div>
          </div>

          <div class="field">
            <label for="attendanceType">勤怠区分</label>
            <select id="attendanceType" v-model="form.attendanceType">
              <option v-for="t in ATTENDANCE_TYPES" :key="t" :value="t">
                {{ t }}
              </option>
            </select>
          </div>

          <div class="field">
            <label>
              在宅区分
              <span v-if="isLocationDisabled" class="field-hint">（有給休暇・欠勤時は不要）</span>
            </label>
            <div class="segmented">
              <button
                v-for="loc in WORK_LOCATION_TYPES"
                :key="loc"
                type="button"
                class="seg-btn"
                :class="{ active: form.workLocationType === loc }"
                :disabled="isLocationDisabled"
                @click="form.workLocationType = loc"
              >
                <Building2 v-if="loc === '出社'" :size="14" />
                <Home v-else-if="loc === '在宅'" :size="14" />
                <MapPin v-else :size="14" />
                <span>{{ loc }}</span>
              </button>
            </div>
          </div>

          <div class="field">
            <label for="remarks">備考</label>
            <textarea
              id="remarks"
              v-model="form.remarks"
              rows="1"
              placeholder="作業内容や連絡事項など..."
            />
          </div>

          <div class="calc-preview">
            <span>実働見込み</span>
            <strong class="mono">{{ formatMinutesAsHours(formWorkingMinutes) }}</strong>
          </div>

          <div class="form-actions">
            <button type="submit" class="btn-primary" :disabled="saving">
              <Save :size="16" />
              <span>{{ saving ? '保存中...' : form.id ? '更新する' : '登録する' }}</span>
            </button>
            <button
              v-if="form.id"
              type="button"
              class="btn-danger"
              :disabled="saving"
              @click="handleDelete"
              aria-label="削除"
            >
              <Trash2 :size="16" />
            </button>
          </div>
        </form>
      </aside>
    </main>
  </div>
</template>

<style scoped>
/* Toolbar */
.attendance-toolbar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 16px;
}

.month-switcher {
  display: flex;
  align-items: center;
  gap: 6px;
  background: var(--surface);
  backdrop-filter: blur(10px);
  border: 1px solid var(--border);
  border-radius: 999px;
  padding: 4px 6px;
  box-shadow: var(--shadow-sm);
}

.month-label {
  font-size: 14px;
  font-weight: 600;
  padding: 0 8px;
}

.icon-btn {
  width: 30px;
  height: 30px;
  border: none;
  border-radius: 999px;
  background: transparent;
  color: var(--text-secondary);
  display: grid;
  place-items: center;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}

.icon-btn:hover {
  background: var(--accent-soft);
  color: var(--accent);
}

.today-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 14px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--surface-solid);
  color: var(--text-primary);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  box-shadow: var(--shadow-sm);
  transition: all 0.15s;
}

.today-btn:hover {
  border-color: var(--border-strong);
  color: var(--accent);
}

.user-switcher {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--surface-solid);
  box-shadow: var(--shadow-sm);
  transition: border-color 0.15s;
}

.user-switcher:focus-within {
  border-color: var(--accent);
}

.user-switcher-icon {
  color: var(--accent);
  flex-shrink: 0;
}

.user-select {
  border: none;
  background: transparent;
  color: var(--text-primary);
  font-size: 13px;
  font-weight: 600;
  font-family: inherit;
  cursor: pointer;
  outline: none;
  padding-right: 4px;
}

.user-readonly-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 14px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--text-primary);
  font-size: 13px;
  font-weight: 600;
}

/* KPI Grid */
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 14px;
}

.kpi-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 16px;
  border-radius: var(--radius-md);
  background: var(--surface);
  backdrop-filter: blur(12px);
  border: 1px solid rgba(255, 255, 255, 0.85);
  box-shadow: var(--shadow-card);
}

.kpi-icon {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.kpi-indigo {
  background: var(--accent-soft);
  color: var(--accent);
}
.kpi-sky {
  background: var(--sky-soft);
  color: var(--sky);
}
.kpi-emerald {
  background: var(--emerald-soft);
  color: var(--emerald);
}
.kpi-amber {
  background: var(--amber-soft);
  color: var(--amber);
}

.kpi-label {
  font-size: 12px;
  color: var(--text-secondary);
  font-weight: 500;
}

.kpi-value {
  font-size: 22px;
  font-weight: 700;
  margin-top: 2px;
  color: var(--text-primary);
}

.kpi-unit {
  font-size: 12px;
  font-weight: 500;
  margin-left: 3px;
  color: var(--text-secondary);
}

/* Main Workspace */
.workspace {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 390px;
  gap: 20px;
  align-items: start;
}

.card {
  background: var(--surface);
  backdrop-filter: blur(14px);
  border: 1px solid rgba(255, 255, 255, 0.9);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-card);
}

.table-card {
  overflow: hidden;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18px 22px 14px;
  border-bottom: 1px solid var(--border);
}

.card-header h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
}

.card-desc {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--text-secondary);
}

.loading-tag {
  font-size: 12px;
  color: var(--accent);
  font-weight: 600;
}

.card-header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.export-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 13px;
  border-radius: 10px;
  border: 1px solid rgba(16, 185, 129, 0.35);
  background: #ecfdf5;
  color: #047857;
  font-size: 12.5px;
  font-weight: 700;
  font-family: inherit;
  cursor: pointer;
  transition: background 0.15s, border-color 0.15s;
}

.export-btn:hover:not(:disabled) {
  background: #d1fae5;
  border-color: rgba(16, 185, 129, 0.6);
}

.export-btn:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.table-wrap {
  overflow-x: auto;
}

.timesheet-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.timesheet-table th {
  text-align: left;
  padding: 10px 14px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--text-secondary);
  background: rgba(248, 250, 252, 0.8);
  border-bottom: 1px solid var(--border);
  white-space: nowrap;
}

.timesheet-table td {
  padding: 10px 14px;
  border-bottom: 1px solid rgba(148, 163, 184, 0.14);
  vertical-align: middle;
  white-space: nowrap;
}

.timesheet-row {
  cursor: pointer;
  transition: background 0.14s ease;
}

.timesheet-row:hover {
  background: rgba(79, 70, 229, 0.045);
}

.timesheet-row.is-sat {
  background: rgba(239, 246, 255, 0.5);
}

.timesheet-row.is-sun {
  background: rgba(255, 241, 242, 0.5);
}

.timesheet-row.is-selected {
  background: rgba(79, 70, 229, 0.09);
  box-shadow: inset 3px 0 0 var(--accent);
}

.date-cell {
  font-weight: 600;
}

.date-cell-inner {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.is-sat .date-cell {
  color: var(--sky);
}

.is-sun .date-cell {
  color: var(--rose);
}

.weekday-pill {
  font-size: 11.5px;
  font-weight: 500;
  opacity: 0.85;
}

.today-dot {
  width: 7px;
  height: 7px;
  border-radius: 999px;
  background: var(--accent);
  margin-left: 2px;
}

.empty-dash {
  color: var(--text-muted);
}

.badge {
  display: inline-block;
  font-size: 11.5px;
  font-weight: 600;
  padding: 3px 9px;
  border-radius: 999px;
}

.badge-indigo {
  background: var(--accent-soft);
  color: var(--accent);
}
.badge-emerald {
  background: var(--emerald-soft);
  color: var(--emerald);
}
.badge-amber {
  background: var(--amber-soft);
  color: var(--amber);
}
.badge-violet {
  background: var(--violet-soft);
  color: var(--violet);
}
.badge-rose {
  background: var(--rose-soft);
  color: var(--rose);
}

.loc-badge {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  font-weight: 600;
  padding: 3px 8px;
  border-radius: 7px;
}

.loc-office {
  background: #f1f5f9;
  color: #334155;
}
.loc-remote {
  background: var(--emerald-soft);
  color: var(--emerald);
}
.loc-out {
  background: var(--sky-soft);
  color: var(--sky);
}

.time-sep {
  margin: 0 4px;
  color: var(--text-muted);
}

.next-day-badge {
  margin-left: 5px;
  font-size: 10px;
  font-weight: 700;
  padding: 2px 5px;
  border-radius: 5px;
  background: var(--violet-soft);
  color: var(--violet);
}

.break-cell {
  color: var(--text-secondary);
  font-size: 12.5px;
}

.night-break {
  color: var(--violet);
  font-size: 11.5px;
}

.hours-cell {
  font-weight: 600;
  color: var(--text-primary);
}

.text-right {
  text-align: right;
}

.remarks-cell {
  max-width: 170px;
  overflow: hidden;
  text-overflow: ellipsis;
  color: var(--text-secondary);
  font-size: 12.5px;
}

/* Sticky Form Card */
.form-card {
  position: sticky;
  top: 14px;
  padding: 16px 20px 16px;
}

.form-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 8px;
}

.form-eyebrow {
  font-size: 11px;
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.06em;
  color: var(--accent);
}

.form-header h2 {
  margin: 3px 0 0;
  font-size: 17px;
  font-weight: 700;
}

.saved-chip {
  font-size: 11px;
  font-weight: 600;
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--emerald-soft);
  color: var(--emerald);
}

.preset-bar {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}

.preset-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 11.5px;
  font-weight: 600;
  padding: 6px 10px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--surface-solid);
  color: var(--text-secondary);
  cursor: pointer;
  transition: all 0.15s;
}

.preset-btn:hover {
  border-color: var(--border-strong);
  color: var(--accent);
  background: var(--accent-soft);
}

.entry-form {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.field-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.field label {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-secondary);
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.inline-icon {
  color: var(--violet);
}

.mini-toggle {
  border: 1px solid var(--border);
  background: var(--surface-solid);
  color: var(--text-secondary);
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
  cursor: pointer;
  transition: all 0.15s;
}

.mini-toggle.active {
  background: var(--violet-soft);
  border-color: rgba(124, 58, 237, 0.35);
  color: var(--violet);
}

.field input,
.field select,
.field textarea {
  width: 100%;
  padding: 7px 10px;
  border-radius: var(--radius-sm);
  border: 1px solid rgba(148, 163, 184, 0.32);
  background: var(--surface-solid);
  color: var(--text-primary);
  font-family: inherit;
  font-size: 13.5px;
  transition: border-color 0.15s, box-shadow 0.15s;
}

.field input:focus,
.field select:focus,
.field textarea:focus {
  outline: none;
  border-color: var(--accent);
  box-shadow: 0 0 0 3px var(--accent-soft);
}

.segmented {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 6px;
  padding: 4px;
  border-radius: 10px;
  background: #f1f5f9;
}

.seg-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 7px 6px;
  border: none;
  border-radius: 7px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s;
}

.seg-btn.active {
  background: var(--surface-solid);
  color: var(--accent);
  box-shadow: var(--shadow-sm);
}

.seg-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.field-hint {
  font-size: 11px;
  font-weight: 500;
  color: var(--text-muted);
}

.calc-preview {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  border-radius: var(--radius-sm);
  background: linear-gradient(135deg, rgba(79, 70, 229, 0.08), rgba(59, 130, 246, 0.08));
  font-size: 13px;
  color: var(--text-secondary);
}

.calc-preview strong {
  font-size: 15px;
  color: var(--accent);
}

.form-actions {
  display: flex;
  gap: 8px;
  margin-top: 2px;
}

.btn-primary {
  flex: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  padding: 11px 16px;
  border: none;
  border-radius: var(--radius-md);
  background: var(--accent-gradient);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  box-shadow: var(--shadow-glow);
  transition: transform 0.12s, opacity 0.15s;
}

.btn-primary:hover:not(:disabled) {
  transform: translateY(-1px);
}

.btn-primary:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.btn-danger {
  width: 44px;
  display: grid;
  place-items: center;
  border: 1px solid rgba(244, 63, 94, 0.25);
  border-radius: var(--radius-md);
  background: var(--rose-soft);
  color: var(--rose);
  cursor: pointer;
  transition: background 0.15s;
}

.btn-danger:hover:not(:disabled) {
  background: rgba(244, 63, 94, 0.2);
}

@media (max-width: 1040px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .workspace {
    grid-template-columns: 1fr;
  }
  .form-card {
    position: static;
  }
}

@media (max-width: 560px) {
  .kpi-grid {
    grid-template-columns: 1fr 1fr;
    gap: 10px;
  }
}
</style>
