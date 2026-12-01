<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import {
  Building2,
  Calendar,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  Home,
  Laptop,
  LogOut,
  MapPin,
  Menu,
  Moon,
  Save,
  Shield,
  Sparkles,
  Trash2,
  User as UserIcon,
  Users,
  Wifi,
  WifiOff,
  X,
} from 'lucide-vue-next'
import {
  ATTENDANCE_TYPES,
  WORK_LOCATION_TYPES,
  calcWorkingMinutes,
  formatMinutesAsHours,
  normalizeTime,
  type AttendanceRecord,
  type AttendanceType,
  type RoleGroup,
  type User,
  type WorkLocationType,
} from './types/attendance'
import {
  OptimisticLockError,
  deleteAttendance,
  fetchCurrentUser,
  fetchMonthlyAttendances,
  fetchRoleGroups,
  fetchUsers,
  logout,
  saveAttendance,
} from './api/attendanceApi'
import LoginView from './components/LoginView.vue'
import RoleGroupMasterView from './components/RoleGroupMasterView.vue'
import UserMasterView from './components/UserMasterView.vue'
import { ERROR_MESSAGES } from './constants/errorMessages'

const today = new Date()
const todayStr = formatDate(today)

const authChecked = ref(false)
const loggedInUser = ref<User | null>(null)
const activeView = ref<'attendance' | 'users' | 'roles'>('attendance')
const canViewAll = computed(() => Boolean(loggedInUser.value?.canViewAll))

const currentYear = ref(today.getFullYear())
const currentMonth = ref(today.getMonth() + 1)
const users = ref<User[]>([])
const roleGroups = ref<RoleGroup[]>([])
const selectedUserId = ref<number | null>(null)
const records = ref<AttendanceRecord[]>([])
const loading = ref(false)
const saving = ref(false)
const apiConnected = ref(true)
const toastMessage = ref<string | null>(null)
const toastType = ref<'success' | 'error'>('success')
const pendingSelectDate = ref<string | null>(null)
const isSidebarOpen = ref(false)

function toggleSidebar() {
  isSidebarOpen.value = !isSidebarOpen.value
}

function closeSidebar() {
  isSidebarOpen.value = false
}

function handleKeydown(e: KeyboardEvent) {
  if (e.key === 'Escape' && isSidebarOpen.value) {
    closeSidebar()
  }
}

const form = reactive<AttendanceRecord>({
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

function formatDate(d: Date): string {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

function addDays(dateStr: string, days: number): string {
  const d = new Date(`${dateStr}T00:00:00`)
  d.setDate(d.getDate() + days)
  return formatDate(d)
}

function showToast(msg: string, type: 'success' | 'error' = 'success') {
  toastType.value = type
  toastMessage.value = msg
  window.setTimeout(() => {
    if (toastMessage.value === msg) {
      toastMessage.value = null
    }
  }, type === 'error' ? 4500 : 2800)
}

async function loadMonth() {
  if (selectedUserId.value === null) return
  loading.value = true
  try {
    records.value = await fetchMonthlyAttendances(
      selectedUserId.value,
      currentYear.value,
      currentMonth.value
    )
    apiConnected.value = true
    if (pendingSelectDate.value) {
      const target = pendingSelectDate.value
      pendingSelectDate.value = null
      selectDate(target)
    }
  } catch (err) {
    apiConnected.value = false
    records.value = []
    pendingSelectDate.value = null
    showToast(err instanceof Error ? err.message : ERROR_MESSAGES.FETCH_ATTENDANCES_FAILED, 'error')
  } finally {
    loading.value = false
  }
}

async function loadUsers(preferredUserId?: number) {
  users.value = await fetchUsers()
  if (users.value.length === 0) {
    selectedUserId.value = null
    return
  }
  const targetId =
    preferredUserId && users.value.some((u) => u.id === preferredUserId)
      ? preferredUserId
      : selectedUserId.value && users.value.some((u) => u.id === selectedUserId.value)
        ? selectedUserId.value
        : users.value[0].id
  if (selectedUserId.value !== targetId) {
    pendingSelectDate.value = form.workDate || todayStr
    selectedUserId.value = targetId
  }
}

async function loadRoleGroups() {
  roleGroups.value = await fetchRoleGroups()
}

async function handleLoggedIn(user: User) {
  loggedInUser.value = user
  activeView.value = 'attendance'
  try {
    pendingSelectDate.value = todayStr
    await Promise.all([loadUsers(user.id), loadRoleGroups()])
  } catch (err) {
    apiConnected.value = false
    showToast(err instanceof Error ? err.message : ERROR_MESSAGES.FETCH_USERS_FAILED, 'error')
  }
}

async function handleLogout() {
  await logout().catch(() => undefined)
  loggedInUser.value = null
  users.value = []
  roleGroups.value = []
  selectedUserId.value = null
  records.value = []
  closeSidebar()
}

async function handleUsersUpdated() {
  await loadUsers()
  if (loggedInUser.value) {
    const updatedSelf = users.value.find((u) => u.id === loggedInUser.value?.id)
    if (updatedSelf) {
      loggedInUser.value = updatedSelf
    }
  }
}

async function handleRoleGroupsUpdated() {
  await loadRoleGroups()
  await handleUsersUpdated()
}

onMounted(async () => {
  window.addEventListener('keydown', handleKeydown)
  try {
    const me = await fetchCurrentUser()
    if (me) {
      await handleLoggedIn(me)
    }
  } catch (err) {
    apiConnected.value = false
    showToast(err instanceof Error ? err.message : ERROR_MESSAGES.FETCH_USERS_FAILED, 'error')
  } finally {
    authChecked.value = true
  }
})

onUnmounted(() => {
  window.removeEventListener('keydown', handleKeydown)
})

watch([currentYear, currentMonth, selectedUserId], ([, , newUserId], [, , oldUserId]) => {
  if (newUserId === null) return
  if (oldUserId !== null && newUserId !== oldUserId && !pendingSelectDate.value) {
    pendingSelectDate.value = form.workDate || todayStr
  }
  loadMonth()
})

const recordMap = computed(() => {
  const map = new Map<string, AttendanceRecord>()
  for (const r of records.value) {
    map.set(r.workDate, r)
  }
  return map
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

// KPI summaries
const workingDaysCount = computed(() =>
  records.value.filter((r) => r.attendanceType !== '欠勤' && r.attendanceType !== '有給休暇').length
)

const totalWorkingMinutes = computed(() =>
  records.value.reduce((sum, r) => sum + (calcWorkingMinutes(r) ?? 0), 0)
)

const remoteDaysCount = computed(() =>
  records.value.filter((r) => r.workLocationType === '在宅' && r.attendanceType !== '有給休暇').length
)

const leaveDaysCount = computed(() =>
  records.value.filter((r) =>
    ['有給休暇', '午前半休', '午後半休'].includes(r.attendanceType)
  ).length
)

const formWorkingMinutes = computed(() => calcWorkingMinutes(form))

const isNextDayEnd = computed(() => Boolean(form.endDate && form.endDate > form.workDate))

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
  if (currentYear.value !== targetYear || currentMonth.value !== targetMonth) {
    pendingSelectDate.value = todayStr
    currentYear.value = targetYear
    currentMonth.value = targetMonth
  } else {
    selectDate(todayStr)
  }
}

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

function toggleNextDayEnd() {
  if (!form.workDate) return
  form.endDate = isNextDayEnd.value ? form.workDate : addDays(form.workDate, 1)
}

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
    form.workLocationType = '出社'
  }
}

async function handleSave() {
  if (!form.workDate || selectedUserId.value === null) return
  const wasUpdate = Boolean(form.id)
  saving.value = true
  try {
    const saved = await saveAttendance({ ...form, userId: selectedUserId.value })
    apiConnected.value = true
    await loadMonth()
    selectDate(saved.workDate)
    showToast(`${form.workDate} の勤怠を${wasUpdate ? '更新' : '登録'}しました`)
  } catch (err) {
    if (err instanceof OptimisticLockError) {
      await loadMonth()
      selectDate(form.workDate)
      showToast(err.message, 'error')
    } else {
      showToast(err instanceof Error ? err.message : ERROR_MESSAGES.SAVE_FAILED, 'error')
    }
  } finally {
    saving.value = false
  }
}

async function handleDelete() {
  if (!form.id) return
  saving.value = true
  try {
    await deleteAttendance(form.id)
    apiConnected.value = true
    const targetDate = form.workDate
    await loadMonth()
    selectDate(targetDate)
    showToast(`${targetDate} の勤怠を削除しました`)
  } catch (err) {
    showToast(err instanceof Error ? err.message : ERROR_MESSAGES.DELETE_FAILED, 'error')
  } finally {
    saving.value = false
  }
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
  <LoginView v-if="authChecked && !loggedInUser" @logged-in="handleLoggedIn" />

  <div v-else-if="loggedInUser" class="app-shell">
    <!-- Toast -->
    <Transition name="toast">
      <div v-if="toastMessage" class="toast" :class="{ 'toast-error': toastType === 'error' }">
        <CheckCircle2 :size="18" />
        <span>{{ toastMessage }}</span>
      </div>
    </Transition>

    <!-- Side Menu Drawer -->
    <Transition name="drawer">
      <div v-if="isSidebarOpen" class="drawer-backdrop" @click.self="closeSidebar">
        <aside class="side-drawer" aria-label="サイドメニュー">
          <div class="drawer-header">
            <div class="drawer-brand">
              <div class="brand-logo drawer-logo">
                <Clock :size="18" />
              </div>
              <div>
                <div class="drawer-title">KINTAI</div>
                <div class="drawer-sub">メニュー</div>
              </div>
            </div>
            <button
              class="icon-btn"
              type="button"
              aria-label="メニューを閉じる"
              @click="closeSidebar"
            >
              <X :size="18" />
            </button>
          </div>

          <div class="drawer-section">
            <div class="drawer-section-title">ナビゲーション</div>
            <button
              class="drawer-nav-item"
              :class="{ active: activeView === 'attendance' }"
              type="button"
              @click="() => { activeView = 'attendance'; closeSidebar() }"
            >
              <Calendar :size="16" />
              <span>月次勤務表</span>
            </button>
            <button
              v-if="canViewAll"
              class="drawer-nav-item"
              :class="{ active: activeView === 'users' }"
              type="button"
              @click="() => { activeView = 'users'; closeSidebar() }"
            >
              <Users :size="16" />
              <span>社員マスター</span>
            </button>
            <button
              v-if="canViewAll"
              class="drawer-nav-item"
              :class="{ active: activeView === 'roles' }"
              type="button"
              @click="() => { activeView = 'roles'; closeSidebar() }"
            >
              <Shield :size="16" />
              <span>権限グループマスター</span>
            </button>
            <button
              class="drawer-nav-item"
              type="button"
              @click="() => { activeView = 'attendance'; goToday(); closeSidebar() }"
            >
              <Clock :size="16" />
              <span>今月・今日へ移動</span>
            </button>
            <div class="drawer-month-actions">
              <button class="drawer-mini-btn" type="button" @click="prevMonth">
                <ChevronLeft :size="15" />
                <span>前月</span>
              </button>
              <button class="drawer-mini-btn" type="button" @click="nextMonth">
                <span>翌月</span>
                <ChevronRight :size="15" />
              </button>
            </div>
          </div>

          <div v-if="canViewAll" class="drawer-section">
            <div class="drawer-section-title">表示ユーザー切り替え</div>
            <button
              v-for="u in users"
              :key="u.id"
              class="drawer-nav-item"
              :class="{ active: activeView === 'attendance' && selectedUserId === u.id }"
              type="button"
              @click="() => { activeView = 'attendance'; selectedUserId = u.id; closeSidebar() }"
            >
              <UserIcon :size="16" />
              <span>{{ u.name }}</span>
            </button>
          </div>

          <div class="drawer-footer">
            <div class="drawer-summary-row">
              <span>ログイン中</span>
              <strong>{{ loggedInUser.name }}（{{ loggedInUser.roleGroupName }}）</strong>
            </div>
            <div class="drawer-summary-row">
              <span>表示中の出勤日数</span>
              <strong class="mono">{{ workingDaysCount }} 日</strong>
            </div>
            <div class="drawer-summary-row">
              <span>総実働時間</span>
              <strong class="mono">{{ formatMinutesAsHours(totalWorkingMinutes) }}</strong>
            </div>
            <div
              class="drawer-status"
              :class="apiConnected ? 'status-online' : 'status-offline'"
            >
              <Wifi v-if="apiConnected" :size="14" />
              <WifiOff v-else :size="14" />
              <span>{{ apiConnected ? 'API接続中' : 'API未接続' }}</span>
            </div>
            <button class="drawer-logout-btn" type="button" @click="handleLogout">
              <LogOut :size="15" />
              <span>ログアウト</span>
            </button>
          </div>
        </aside>
      </div>
    </Transition>

    <!-- Header -->
    <header class="topbar">
      <div class="brand">
        <button
          class="hamburger-btn"
          type="button"
          aria-label="メニューを開く"
          :aria-expanded="isSidebarOpen"
          @click="toggleSidebar"
        >
          <Menu :size="20" />
        </button>
        <div class="brand-logo">
          <Clock :size="20" />
        </div>
        <div>
          <div class="brand-title-row">
            <h1>KINTAI</h1>
            <span class="tech-pill">Vue + Spring Boot + MyBatis</span>
          </div>
          <p class="brand-sub">シンプル＆スマートな月次勤務表</p>
        </div>
      </div>

      <div class="header-controls">
        <div
          class="status-pill"
          :class="apiConnected ? 'status-online' : 'status-offline'"
          :title="
            apiConnected
              ? 'Spring Boot + PostgreSQL API 接続中'
              : 'Spring Boot API に接続できていません'
          "
        >
          <Wifi v-if="apiConnected" :size="14" />
          <WifiOff v-else :size="14" />
          <span>{{ apiConnected ? 'API接続中' : 'API未接続' }}</span>
        </div>

        <template v-if="activeView === 'attendance'">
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
          <div v-else class="user-readonly-pill" title="一般権限のため本人のみ表示">
            <UserIcon :size="15" class="user-switcher-icon" />
            <span>{{ loggedInUser.name }}</span>
          </div>
        </template>

        <button class="today-btn" type="button" @click="handleLogout" title="ログアウト">
          <LogOut :size="15" />
          <span>ログアウト</span>
        </button>
      </div>
    </header>

    <template v-if="activeView === 'attendance'">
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
      <!-- Left: Monthly Table -->
      <section class="card table-card">
        <div class="card-header">
          <div>
            <h2>月次勤務表</h2>
            <p class="card-desc">行をクリックすると右側のフォームで編集できます</p>
          </div>
          <span v-if="loading" class="loading-tag">読み込み中...</span>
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
                  <span class="day-num">{{ String(row.day).padStart(2, '0') }}</span>
                  <span class="weekday-pill">({{ row.weekday }})</span>
                  <span v-if="row.isToday" class="today-dot" title="今日" />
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
                    v-if="row.record"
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

      <!-- Right: Sticky Form -->
      <aside class="card form-card">
        <div class="form-header">
          <div>
            <span class="form-eyebrow">{{ form.id ? '勤怠を編集' : '新規入力' }}</span>
            <h2>{{ selectedDateLabel(form.workDate) }}</h2>
          </div>
          <span v-if="form.id" class="saved-chip">登録済</span>
        </div>

        <!-- Quick Presets -->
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
          <!-- 日付選択 -->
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

          <!-- 開始時刻 / 終了時刻 -->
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

          <!-- 終了日付 -->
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

          <!-- 休憩時間 / 深夜休憩 -->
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

          <!-- 勤怠区分 -->
          <div class="field">
            <label for="attendanceType">勤怠区分</label>
            <select id="attendanceType" v-model="form.attendanceType">
              <option v-for="t in ATTENDANCE_TYPES" :key="t" :value="t">
                {{ t }}
              </option>
            </select>
          </div>

          <!-- 在宅区分 -->
          <div class="field">
            <label>在宅区分</label>
            <div class="segmented">
              <button
                v-for="loc in WORK_LOCATION_TYPES"
                :key="loc"
                type="button"
                class="seg-btn"
                :class="{ active: form.workLocationType === loc }"
                @click="form.workLocationType = loc"
              >
                <Building2 v-if="loc === '出社'" :size="14" />
                <Home v-else-if="loc === '在宅'" :size="14" />
                <MapPin v-else :size="14" />
                <span>{{ loc }}</span>
              </button>
            </div>
          </div>

          <!-- 備考 -->
          <div class="field">
            <label for="remarks">備考</label>
            <textarea
              id="remarks"
              v-model="form.remarks"
              rows="2"
              placeholder="作業内容や連絡事項など..."
            />
          </div>

          <!-- Live Calculation Preview -->
          <div class="calc-preview">
            <span>実働見込み</span>
            <strong class="mono">{{ formatMinutesAsHours(formWorkingMinutes) }}</strong>
          </div>

          <!-- Actions -->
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
    </template>

    <UserMasterView
      v-else-if="activeView === 'users' && canViewAll"
      :users="users"
      :role-groups="roleGroups"
      @updated="handleUsersUpdated"
      @toast="showToast"
    />

    <RoleGroupMasterView
      v-else-if="activeView === 'roles' && canViewAll"
      :role-groups="roleGroups"
      @updated="handleRoleGroupsUpdated"
      @toast="showToast"
    />
  </div>
</template>

<style scoped>
.app-shell {
  max-width: 1360px;
  margin: 0 auto;
  padding: 24px 24px 48px;
}

/* Toast */
.toast {
  position: fixed;
  top: 20px;
  right: 24px;
  z-index: 100;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 18px;
  border-radius: 999px;
  background: #0f172a;
  color: #ffffff;
  font-size: 13px;
  font-weight: 600;
  box-shadow: 0 12px 30px rgba(15, 23, 42, 0.22);
}

.toast.toast-error {
  background: #be123c;
}

.toast-enter-active,
.toast-leave-active {
  transition: all 0.25s ease;
}
.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(-10px);
}

/* Header */
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
  margin-bottom: 22px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 14px;
}

.hamburger-btn {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  border: 1px solid var(--border);
  background: var(--surface-solid);
  color: var(--text-primary);
  display: grid;
  place-items: center;
  cursor: pointer;
  box-shadow: var(--shadow-sm);
  transition: border-color 0.15s, color 0.15s, background 0.15s;
}

.hamburger-btn:hover {
  border-color: var(--border-strong);
  color: var(--accent);
  background: var(--accent-soft);
}

/* Side Menu Drawer */
.drawer-backdrop {
  position: fixed;
  inset: 0;
  z-index: 90;
  background: rgba(15, 23, 42, 0.36);
  backdrop-filter: blur(3px);
  display: flex;
}

.side-drawer {
  width: 280px;
  max-width: 85vw;
  height: 100%;
  background: var(--surface-solid);
  border-right: 1px solid var(--border);
  box-shadow: 12px 0 32px rgba(15, 23, 42, 0.16);
  padding: 20px 18px;
  display: flex;
  flex-direction: column;
  gap: 20px;
  overflow-y: auto;
}

.drawer-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--border);
}

.drawer-brand {
  display: flex;
  align-items: center;
  gap: 10px;
}

.drawer-logo {
  width: 34px;
  height: 34px;
  border-radius: 10px;
}

.drawer-title {
  font-size: 16px;
  font-weight: 800;
  letter-spacing: 0.04em;
}

.drawer-sub {
  font-size: 11px;
  color: var(--text-secondary);
}

.drawer-section {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.drawer-section-title {
  font-size: 11px;
  font-weight: 700;
  color: var(--text-secondary);
  letter-spacing: 0.04em;
  padding: 0 6px 4px;
}

.drawer-nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid transparent;
  background: transparent;
  color: var(--text-primary);
  font-size: 13px;
  font-weight: 600;
  font-family: inherit;
  cursor: pointer;
  text-align: left;
  transition: background 0.15s, color 0.15s, border-color 0.15s;
}

.drawer-nav-item:hover {
  background: var(--accent-soft);
  color: var(--accent);
}

.drawer-nav-item.active {
  background: var(--accent-soft);
  color: var(--accent);
  border-color: var(--border-strong);
}

.drawer-month-actions {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  margin-top: 4px;
}

.drawer-mini-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 8px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--text-primary);
  font-size: 12px;
  font-weight: 600;
  font-family: inherit;
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s;
}

.drawer-mini-btn:hover {
  border-color: var(--border-strong);
  color: var(--accent);
}

.drawer-footer {
  margin-top: auto;
  padding-top: 14px;
  border-top: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.drawer-summary-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--text-secondary);
}

.drawer-summary-row strong {
  color: var(--text-primary);
  font-size: 13px;
}

.drawer-status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  padding-top: 4px;
}

.drawer-logout-btn {
  margin-top: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  padding: 9px 12px;
  border-radius: 10px;
  border: 1px solid #fecdd3;
  background: #fff1f2;
  color: #be123c;
  font-size: 13px;
  font-weight: 700;
  font-family: inherit;
  cursor: pointer;
}

.drawer-enter-active,
.drawer-leave-active {
  transition: opacity 0.2s ease;
}
.drawer-enter-active .side-drawer,
.drawer-leave-active .side-drawer {
  transition: transform 0.22s ease;
}
.drawer-enter-from,
.drawer-leave-to {
  opacity: 0;
}
.drawer-enter-from .side-drawer,
.drawer-leave-to .side-drawer {
  transform: translateX(-100%);
}

.brand-logo {
  width: 44px;
  height: 44px;
  border-radius: 14px;
  background: var(--accent-gradient);
  color: #fff;
  display: grid;
  place-items: center;
  box-shadow: var(--shadow-glow);
}

.brand-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.brand h1 {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 0.04em;
}

.tech-pill {
  font-size: 11px;
  font-weight: 600;
  padding: 3px 9px;
  border-radius: 999px;
  background: var(--accent-soft);
  color: var(--accent);
}

.brand-sub {
  margin: 2px 0 0;
  font-size: 12.5px;
  color: var(--text-secondary);
}

.header-controls {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  font-weight: 600;
  padding: 7px 12px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--surface);
  backdrop-filter: blur(10px);
}

.status-online {
  color: var(--emerald);
}

.status-offline {
  color: var(--amber);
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
  margin-bottom: 20px;
}

.kpi-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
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
  display: flex;
  align-items: center;
  gap: 5px;
  font-weight: 600;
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

/* Badges */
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
  top: 20px;
  padding: 20px 22px 22px;
}

.form-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 14px;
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
  margin-bottom: 16px;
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
  gap: 13px;
}

.field-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 5px;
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
  padding: 9px 11px;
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

.calc-preview {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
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
  .app-shell {
    padding: 16px 14px 36px;
  }
  .kpi-grid {
    grid-template-columns: 1fr 1fr;
    gap: 10px;
  }
}
</style>
