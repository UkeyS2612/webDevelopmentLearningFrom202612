<script setup lang="ts">
/**
 * 社員一覧画面（管理者専用）。
 * ひらがな先頭2文字のブラインドインデックス検索とページネーション付き一覧を提供する。
 *
 * 【データ取得方針】
 * プルダウン用の全件キャッシュ（useAppState.users）とは切り離し、
 * 画面ローカルからページネーション API（fetchUsersPage）を直接呼び出して表示する。
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ChevronLeft, ChevronRight, Pencil, Search, Trash2, UserPlus, Users, X } from 'lucide-vue-next'
import { fetchUsersPage } from '../api/attendanceApi'
import { useAppState } from '../composables/useAppState'
import type { User } from '../types/attendance'

const router = useRouter()
const { withLoading } = useAppState()

const loading = ref(false)
/** 検索ボックスで入力中の文字列（検索実行前の一時入力値） */
const searchPrefix = ref('')
/** 検索ボタン押下で確定し、現在の一覧取得・ページングに適用されている検索条件 */
const appliedPrefix = ref('')
const currentPage = ref(1)
const pageSize = ref(20)
const total = ref(0)
const totalPages = ref(1)
const displayedUsers = ref<User[]>([])

/** 表示件数範囲のサマリー表記（例: 全 502 名中 1〜20 名） */
const rangeLabel = computed(() => {
  if (total.value === 0) return '0 件'
  const start = (currentPage.value - 1) * pageSize.value + 1
  const end = Math.min(currentPage.value * pageSize.value, total.value)
  return `全 ${total.value} 名中 ${start}〜${end} 名`
})

/** ページネーションバーに表示する最大5件分のページ番号配列 */
const pageNumbers = computed(() => {
  const totalP = totalPages.value
  const cur = currentPage.value
  const start = Math.max(1, cur - 2)
  const end = Math.min(totalP, start + 4)
  const adjustedStart = Math.max(1, end - 4)
  const nums: number[] = []
  for (let i = adjustedStart; i <= end; i++) {
    nums.push(i)
  }
  return nums
})

/** 現在の検索条件・ページ番号・表示件数で社員一覧 API を呼び出す */
async function loadPage() {
  await withLoading(loading, async () => {
    const res = await fetchUsersPage(
      currentPage.value,
      pageSize.value,
      appliedPrefix.value || undefined
    )
    displayedUsers.value = res.items
    total.value = res.total
    currentPage.value = res.page
    totalPages.value = res.totalPages
  })
}

onMounted(() => {
  loadPage()
})

// 1ページあたりの表示件数が変更されたら1ページ目に戻して再取得する
watch(pageSize, () => {
  currentPage.value = 1
  loadPage()
})

/** 入力中の検索文字列を確定条件へ反映し、1ページ目から検索し直す */
function handleSearch() {
  appliedPrefix.value = searchPrefix.value.trim()
  currentPage.value = 1
  loadPage()
}

/** 検索条件をクリアして全件一覧の1ページ目へ戻す */
function clearSearch() {
  searchPrefix.value = ''
  appliedPrefix.value = ''
  currentPage.value = 1
  loadPage()
}

/** 指定ページへ移動して一覧を再取得する */
function goToPage(page: number) {
  if (page < 1 || page > totalPages.value || page === currentPage.value) return
  currentPage.value = page
  loadPage()
}

/** ISO 日時文字列から登録日（YYYY-MM-DD）を取り出す */
function formatCreatedAt(val?: string): string {
  if (!val) return '—'
  return val.slice(0, 10)
}
</script>

<template>
  <main class="single-panel">
    <section class="panel">
      <div class="panel-header">
        <div class="panel-title">
          <Users :size="18" />
          <h2>ユーザー一覧</h2>
          <span class="count-pill">{{ total }} 名</span>
        </div>
        <button class="create-btn" type="button" @click="router.push({ name: 'user-create' })">
          <UserPlus :size="15" />
          <span>ユーザー登録</span>
        </button>
      </div>

      <form class="search-bar" @submit.prevent="handleSearch">
        <div class="search-input-wrap">
          <Search :size="15" class="search-icon" />
          <input
            v-model="searchPrefix"
            type="text"
            placeholder="ひらがなの先頭2文字で検索（例: しま）"
          />
          <button
            v-if="searchPrefix"
            class="search-clear"
            type="button"
            aria-label="検索クリア"
            @click="clearSearch"
          >
            <X :size="14" />
          </button>
        </div>
        <button class="search-btn" type="submit" :disabled="loading">
          {{ loading ? '検索中...' : '検索' }}
        </button>
      </form>

      <div class="table-wrap">
        <table class="user-table">
          <thead>
            <tr>
              <th>ID</th>
              <th>氏名</th>
              <th>ふりがな</th>
              <th>ログインID</th>
              <th>権限グループ</th>
              <th>登録日</th>
              <th class="actions-col">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="!loading && displayedUsers.length === 0">
              <td colspan="7" class="empty-row">該当するユーザーがいません</td>
            </tr>
            <tr v-for="u in displayedUsers" :key="u.id">
              <td class="mono">{{ u.id }}</td>
              <td class="name-cell">{{ u.name }}</td>
              <td>{{ u.nameKana }}</td>
              <td class="mono">{{ u.loginId }}</td>
              <td>
                <span class="role-badge" :class="u.canViewAll ? 'role-admin' : 'role-general'">
                  {{ u.roleGroupName }}
                </span>
              </td>
              <td class="mono">{{ formatCreatedAt(u.createdAt) }}</td>
              <td class="actions-col">
                <div class="row-actions">
                  <button
                    class="row-btn"
                    type="button"
                    @click="router.push({ name: 'user-edit', params: { id: u.id } })"
                  >
                    <Pencil :size="13" />
                    <span>変更</span>
                  </button>
                  <button
                    class="row-btn row-btn-danger"
                    type="button"
                    @click="router.push({ name: 'user-delete', params: { id: u.id } })"
                  >
                    <Trash2 :size="13" />
                    <span>削除</span>
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- Pagination Bar -->
      <div class="pagination-bar">
        <div class="pagination-info">
          <span class="mono">{{ rangeLabel }}</span>
          <select v-model.number="pageSize" class="page-size-select" aria-label="表示件数">
            <option :value="20">20件 / ページ</option>
            <option :value="50">50件 / ページ</option>
            <option :value="100">100件 / ページ</option>
          </select>
        </div>

        <div class="pagination-controls">
          <button
            class="page-btn"
            type="button"
            :disabled="currentPage <= 1 || loading"
            @click="goToPage(currentPage - 1)"
            aria-label="前のページ"
          >
            <ChevronLeft :size="15" />
            <span>前へ</span>
          </button>

          <button
            v-for="p in pageNumbers"
            :key="p"
            class="page-num-btn mono"
            :class="{ active: p === currentPage }"
            type="button"
            :disabled="loading"
            @click="goToPage(p)"
          >
            {{ p }}
          </button>

          <button
            class="page-btn"
            type="button"
            :disabled="currentPage >= totalPages || loading"
            @click="goToPage(currentPage + 1)"
            aria-label="次のページ"
          >
            <span>次へ</span>
            <ChevronRight :size="15" />
          </button>
        </div>
      </div>
    </section>
  </main>
</template>

<style scoped>
.single-panel {
  max-width: 1020px;
}

.panel {
  background: var(--surface-solid);
  border: 1px solid var(--border);
  border-radius: 18px;
  padding: 22px;
  box-shadow: var(--shadow-sm);
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.panel-title {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--accent);
}

.panel-title h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.count-pill {
  font-size: 12px;
  font-weight: 700;
  color: var(--accent);
  background: var(--accent-soft);
  padding: 4px 10px;
  border-radius: 999px;
}

.create-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 14px;
  border-radius: 10px;
  border: none;
  background: linear-gradient(135deg, var(--accent), #6366f1);
  color: #ffffff;
  font-size: 13px;
  font-weight: 700;
  font-family: inherit;
  cursor: pointer;
  box-shadow: 0 4px 12px rgba(79, 70, 229, 0.22);
}

.create-btn:hover {
  opacity: 0.94;
}

.search-bar {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
}

.search-input-wrap {
  position: relative;
  flex: 1;
  display: flex;
  align-items: center;
}

.search-icon {
  position: absolute;
  left: 11px;
  color: var(--text-secondary);
  pointer-events: none;
}

.search-input-wrap input {
  width: 100%;
  padding: 9px 30px 9px 34px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--surface);
  font-size: 13px;
  font-family: inherit;
  color: var(--text-primary);
  outline: none;
}

.search-input-wrap input:focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px var(--accent-soft);
}

.search-clear {
  position: absolute;
  right: 8px;
  border: none;
  background: transparent;
  color: var(--text-secondary);
  cursor: pointer;
  display: grid;
  place-items: center;
  padding: 2px;
}

.search-btn {
  padding: 8px 16px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--text-primary);
  font-size: 13px;
  font-weight: 600;
  font-family: inherit;
  cursor: pointer;
}

.search-btn:hover:not(:disabled) {
  border-color: var(--border-strong);
  color: var(--accent);
}

.table-wrap {
  overflow-x: auto;
}

.user-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.user-table th {
  text-align: left;
  font-size: 11px;
  font-weight: 700;
  color: var(--text-secondary);
  padding: 10px 12px;
  border-bottom: 1px solid var(--border);
}

.user-table td {
  padding: 12px;
  border-bottom: 1px solid var(--border);
}

.name-cell {
  font-weight: 700;
}

.role-badge {
  display: inline-block;
  font-size: 11px;
  font-weight: 700;
  padding: 3px 9px;
  border-radius: 999px;
}

.role-admin {
  background: #e0e7ff;
  color: #3730a3;
}

.role-general {
  background: #f1f5f9;
  color: #475569;
}

.actions-col {
  text-align: right !important;
}

.row-actions {
  display: inline-flex;
  gap: 6px;
}

.row-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 5px 10px;
  border-radius: 8px;
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--text-primary);
  font-size: 12px;
  font-weight: 600;
  font-family: inherit;
  cursor: pointer;
}

.row-btn:hover {
  border-color: var(--border-strong);
  color: var(--accent);
}

.row-btn-danger {
  border-color: #fecdd3;
  background: #fff1f2;
  color: #be123c;
}

.empty-row {
  text-align: center;
  color: var(--text-secondary);
  padding: 20px !important;
}

.pagination-bar {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.pagination-info {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 12.5px;
  color: var(--text-secondary);
}

.page-size-select {
  padding: 5px 10px;
  border-radius: 8px;
  border: 1px solid var(--border);
  background: var(--surface);
  font-size: 12px;
  font-family: inherit;
  color: var(--text-primary);
}

.pagination-controls {
  display: flex;
  align-items: center;
  gap: 6px;
}

.page-btn,
.page-num-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 6px 10px;
  border-radius: 8px;
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--text-primary);
  font-size: 12px;
  font-weight: 600;
  font-family: inherit;
  cursor: pointer;
}

.page-num-btn.active {
  background: var(--accent);
  border-color: var(--accent);
  color: #ffffff;
}

.page-btn:disabled,
.page-num-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
</style>
