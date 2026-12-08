<script setup lang="ts">
/**
 * アプリ全体のレイアウトシェル（ヘッダー・サイドメニュー・トースト通知・RouterView）。
 * ログイン画面以外の全画面で共通のナビゲーションと月次サマリーバーを提供する。
 */
import { onMounted, onUnmounted, ref } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import {
  Calendar,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Clock,
  LogOut,
  Menu,
  User as UserIcon,
  UserPlus,
  Users,
  Wifi,
  WifiOff,
  X,
} from 'lucide-vue-next'
import { useAppState } from './composables/useAppState'
import { formatMinutesAsHours } from './types/attendance'

const route = useRoute()
const router = useRouter()

// --- グローバル共有状態（useAppState から受け取る認証・年月・共通UI状態） ---
const {
  loggedInUser,
  canViewAll,
  currentYear,
  currentMonth,
  users,
  selectedUserId,
  isBusy,
  apiConnected,
  toastMessage,
  toastType,
  workingDaysCount,
  totalWorkingMinutes,
  handleLogout,
  prevMonth,
  nextMonth,
  goToday,
} = useAppState()

// --- このレイアウトコンポーネントローカルの UI 状態 ---
/** サイドメニューの開閉状態 */
const isSidebarOpen = ref(false)

/** サイドメニューの開閉を切り替える */
function toggleSidebar() {
  isSidebarOpen.value = !isSidebarOpen.value
}

/** サイドメニューを閉じる */
function closeSidebar() {
  isSidebarOpen.value = false
}

/** 指定ルートへ遷移し、サイドメニューを閉じる */
function navigateTo(name: string) {
  router.push({ name })
  closeSidebar()
}

/** ログアウトAPIを呼び出し、セッション状態をクリアしてログイン画面へ戻す */
async function onLogout() {
  await handleLogout()
  closeSidebar()
  await router.push({ name: 'login' })
}

/** Escape キー押下でサイドメニューを閉じるキーボードショートカット */
function handleKeydown(e: KeyboardEvent) {
  if (e.key === 'Escape' && isSidebarOpen.value) {
    closeSidebar()
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown)
})

onUnmounted(() => {
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <!-- ログイン画面は共通ヘッダー・サイドメニューを出さず単体で描画する -->
  <RouterView v-if="route.name === 'login'" />

  <div v-else-if="loggedInUser" class="app-shell">
    <!-- Toast -->
    <Transition name="toast">
      <div v-if="toastMessage" class="toast" :class="{ 'toast-error': toastType === 'error' }">
        <CheckCircle2 :size="18" />
        <span>{{ toastMessage }}</span>
      </div>
    </Transition>

    <!-- Global Busy Spinner Overlay（watch対象取得・更新系API実行中の操作ロック＆スピナー表示） -->
    <div
      v-if="isBusy"
      class="global-spinner-backdrop"
      role="status"
      aria-live="polite"
      aria-busy="true"
    >
      <div class="global-spinner-card">
        <span class="global-spinner-ring" aria-hidden="true" />
        <span class="global-spinner-text">処理中...</span>
      </div>
    </div>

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
              :class="{ active: route.name === 'attendance' }"
              type="button"
              @click="navigateTo('attendance')"
            >
              <Calendar :size="16" />
              <span>月次勤務表</span>
            </button>
            <button
              class="drawer-nav-item"
              type="button"
              @click="() => { goToday(); navigateTo('attendance') }"
            >
              <Clock :size="16" />
              <span>今月・今日へ移動</span>
            </button>
            <div class="drawer-month-actions">
              <button class="drawer-mini-btn" type="button" :disabled="isBusy" @click="prevMonth">
                <ChevronLeft :size="15" />
                <span>前月</span>
              </button>
              <button class="drawer-mini-btn" type="button" :disabled="isBusy" @click="nextMonth">
                <span>翌月</span>
                <ChevronRight :size="15" />
              </button>
            </div>
          </div>

          <div v-if="canViewAll" class="drawer-section">
            <div class="drawer-section-title">ユーザー管理</div>
            <button
              class="drawer-nav-item drawer-sub-item"
              :class="{
                active:
                  route.name === 'user-list' ||
                  route.name === 'user-edit' ||
                  route.name === 'user-delete',
              }"
              type="button"
              @click="navigateTo('user-list')"
            >
              <Users :size="15" />
              <span>ユーザー一覧</span>
            </button>
            <button
              class="drawer-nav-item drawer-sub-item"
              :class="{ active: route.name === 'user-create' }"
              type="button"
              @click="navigateTo('user-create')"
            >
              <UserPlus :size="15" />
              <span>ユーザー登録</span>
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
            <button class="drawer-logout-btn" type="button" @click="onLogout">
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
        <button
          class="brand-logo"
          type="button"
          title="月次勤務表へ"
          aria-label="月次勤務表へ"
          @click="router.push({ name: 'attendance' })"
        >
          <Clock :size="20" />
        </button>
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

        <!-- 月次勤務表画面を表示中の場合のみ、ヘッダーに月切替・社員切替コントロールを表示 -->
        <template v-if="route.name === 'attendance'">
          <div class="month-switcher">
            <button class="icon-btn" type="button" :disabled="isBusy" @click="prevMonth" aria-label="前月">
              <ChevronLeft :size="18" />
            </button>
            <span class="month-label mono">{{ currentYear }}年 {{ String(currentMonth).padStart(2, '0') }}月</span>
            <button class="icon-btn" type="button" :disabled="isBusy" @click="nextMonth" aria-label="翌月">
              <ChevronRight :size="18" />
            </button>
          </div>

          <button class="today-btn" type="button" :disabled="isBusy" @click="goToday">
            <Calendar :size="15" />
            <span>今日</span>
          </button>

          <div v-if="canViewAll" class="user-switcher">
            <UserIcon :size="15" class="user-switcher-icon" />
            <select
              v-model="selectedUserId"
              class="user-select"
              aria-label="ユーザー切り替え"
              :disabled="users.length === 0 || isBusy"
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

        <button class="today-btn" type="button" @click="onLogout" title="ログアウト">
          <LogOut :size="15" />
          <span>ログアウト</span>
        </button>
      </div>
    </header>

    <RouterView />
  </div>
</template>

<style scoped>
.app-shell {
  max-width: 1360px;
  margin: 0 auto;
  padding: 14px 24px 40px;
}

/* Global Busy Spinner Overlay（0msから操作ブロックしつつ、150ms遅延表示で高速通信時のチラつきを防止） */
.global-spinner-backdrop {
  position: fixed;
  inset: 0;
  z-index: 90;
  display: grid;
  place-items: center;
  background: rgba(15, 23, 42, 0.16);
  backdrop-filter: blur(1.5px);
  cursor: wait;
  opacity: 0;
  animation: spinner-reveal 0.14s ease 0.15s forwards;
}

.global-spinner-card {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 12px 20px;
  border-radius: 14px;
  background: var(--surface-solid, #ffffff);
  border: 1px solid var(--border, rgba(15, 23, 42, 0.1));
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.16);
}

.global-spinner-ring {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  border: 2.5px solid rgba(59, 130, 246, 0.22);
  border-top-color: var(--accent, #2563eb);
  animation: spinner-rotate 0.75s linear infinite;
}

.global-spinner-text {
  font-size: 13px;
  font-weight: 700;
  color: var(--text-primary, #0f172a);
}

@keyframes spinner-reveal {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

@keyframes spinner-rotate {
  to {
    transform: rotate(360deg);
  }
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
  margin-bottom: 14px;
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

.drawer-sub-item {
  padding-left: 20px;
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
  width: 42px;
  height: 42px;
  border: none;
  border-radius: 12px;
  background: var(--accent-gradient);
  color: #fff;
  display: grid;
  place-items: center;
  box-shadow: var(--shadow-glow);
  cursor: pointer;
  transition: transform 0.14s, opacity 0.14s;
}

.brand-logo:hover {
  transform: translateY(-1px);
  opacity: 0.94;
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
  color: var(--accent);
  background: var(--accent-soft);
  padding: 3px 9px;
  border-radius: 999px;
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

@media (max-width: 560px) {
  .app-shell {
    padding: 16px 14px 36px;
  }
}
</style>
