<script setup lang="ts">
/**
 * 選択日の勤怠登録・更新・削除フォームコンポーネント。
 * 親（AttendanceView.vue）から選択日・該当レコード・社員 ID・保存中フラグを受け取り、
 * フォームのローカル状態（reactive）および入力補助ロジック（プリセット・翌日退勤・実働見込み計算等）を内部で管理する。
 * 日付変更・保存・削除の操作のみ emit で親へ通知し、Props の直接変更を避ける。
 */
import { computed, reactive, watch } from 'vue'
import {
  Building2,
  Home,
  Laptop,
  MapPin,
  Moon,
  Save,
  Sparkles,
  Trash2,
} from 'lucide-vue-next'
import { formatDate } from '../../composables/useAppState'
import {
  ATTENDANCE_TYPES,
  WORK_LOCATION_TYPES,
  calcWorkingMinutes,
  formatMinutesAsHours,
  normalizeTime,
  type AttendanceFormState,
  type AttendanceRecord,
} from '../../types/attendance'

const props = defineProps<{
  /** 現在選択中の勤務日（YYYY-MM-DD） */
  workDate: string
  /** 選択中の勤務日に該当する保存済みレコード（未登録日は null） */
  record: AttendanceRecord | null
  /** 対象社員 ID */
  userId: number | null
  /** 保存・削除の通信中フラグ */
  saving: boolean
}>()

const emit = defineEmits<{
  selectDate: [workDate: string]
  save: [form: AttendanceFormState]
  delete: [id: number, workDate: string]
}>()

const WEEKDAYS = ['日', '月', '火', '水', '木', '金', '土']

const form = reactive<AttendanceFormState>({
  id: undefined,
  userId: 0,
  workDate: '',
  startTime: '09:00',
  endTime: '18:00',
  endDate: '',
  breakMinutes: 60,
  lateNightBreakMinutes: 0,
  attendanceType: '通常勤務',
  workLocationType: '出社',
  remarks: '',
  updatedAt: undefined,
})

/** 親から渡された選択日・レコード・社員 ID に合わせてローカルフォーム状態を同期する */
function syncForm() {
  const existing = props.record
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
    form.userId = props.userId ?? 0
    form.workDate = props.workDate
    form.startTime = '09:00'
    form.endTime = '18:00'
    form.endDate = props.workDate
    form.breakMinutes = 60
    form.lateNightBreakMinutes = 0
    form.attendanceType = '通常勤務'
    form.workLocationType = '出社'
    form.remarks = ''
    form.updatedAt = undefined
  }
}

watch(
  [() => props.workDate, () => props.record, () => props.userId],
  syncForm,
  { immediate: true }
)

/** 指定日付文字列（YYYY-MM-DD）に日数を加算した日付文字列を返す（翌日退勤の計算用） */
function addDays(dateStr: string, days: number): string {
  const d = new Date(`${dateStr}T00:00:00`)
  d.setDate(d.getDate() + days)
  return formatDate(d)
}

/** 選択日付をフォームヘッダー表示用の「YYYY年M月D日 (曜)」形式へ整形する */
const dateLabel = computed(() => {
  if (!form.workDate) return ''
  const d = new Date(`${form.workDate}T00:00:00`)
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日 (${WEEKDAYS[d.getDay()]})`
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

function handleSubmit() {
  emit('save', { ...form })
}

function handleDelete() {
  if (!form.id) return
  emit('delete', form.id, form.workDate)
}
</script>

<template>
  <aside class="card form-card">
    <div class="form-header">
      <div>
        <span class="form-eyebrow">{{ form.id ? '勤怠を編集' : '新規入力' }}</span>
        <h2>{{ dateLabel }}</h2>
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

    <form class="entry-form" @submit.prevent="handleSubmit">
      <div class="field">
        <label for="workDate">日付選択</label>
        <input
          id="workDate"
          type="date"
          :value="form.workDate"
          @input="emit('selectDate', ($event.target as HTMLInputElement).value)"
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
</template>

<style scoped>
.card {
  background: var(--surface);
  backdrop-filter: blur(14px);
  border: 1px solid rgba(255, 255, 255, 0.9);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-card);
}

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
  .form-card {
    position: static;
  }
}
</style>
