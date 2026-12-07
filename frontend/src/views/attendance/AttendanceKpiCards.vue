<script setup lang="ts">
/**
 * 月次勤務表上部の KPI サマリーカード群（出勤日数・総実働時間・在宅勤務・休暇/半休）。
 * 集計値は親コンポーネント（AttendanceView.vue）から props で受け取り、表示のみを担当する。
 */
import { Calendar, Clock, Home, Sparkles } from 'lucide-vue-next'
import { formatMinutesAsHours } from '../../types/attendance'

defineProps<{
  workingDaysCount: number
  totalWorkingMinutes: number
  remoteDaysCount: number
  leaveDaysCount: number
}>()
</script>

<template>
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
</template>

<style scoped>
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

@media (max-width: 1040px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 560px) {
  .kpi-grid {
    grid-template-columns: 1fr 1fr;
    gap: 10px;
  }
}
</style>
