<script setup lang="ts">
/**
 * 月次勤務表の1日〜末日一覧テーブルおよび Excel 出力ヘッダー。
 * 行データ・選択状態は親（AttendanceView.vue）から受け取り、行選択・Excel 出力イベントを emit する。
 */
import { Building2, FileSpreadsheet, Home, MapPin } from 'lucide-vue-next'
import {
  formatMinutesAsHours,
  normalizeTime,
  type AttendanceRecord,
  type AttendanceType,
  type WorkLocationType,
} from '../../types/attendance'

/** 月次勤務表テーブルの1日分の表示行データ */
export interface DayRow {
  dateStr: string
  day: number
  weekday: string
  weekdayIndex: number
  isToday: boolean
  record: AttendanceRecord | null
  workingMinutes: number | null
}

defineProps<{
  rows: DayRow[]
  selectedWorkDate: string
  loading: boolean
  exporting: boolean
  exportDisabled: boolean
}>()

const emit = defineEmits<{
  selectDate: [dateStr: string]
  exportExcel: []
}>()

/** 勤怠区分に応じたバッジ色クラスを返す */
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

/** 勤務場所区分に応じたバッジ色クラスを返す */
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
</script>

<template>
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
          :disabled="exporting || exportDisabled"
          @click="emit('exportExcel')"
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
            v-for="row in rows"
            :key="row.dateStr"
            class="timesheet-row"
            :class="{
              'is-selected': selectedWorkDate === row.dateStr,
              'is-sat': row.weekdayIndex === 6,
              'is-sun': row.weekdayIndex === 0,
              'is-today': row.isToday,
            }"
            @click="emit('selectDate', row.dateStr)"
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
</template>

<style scoped>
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
</style>
