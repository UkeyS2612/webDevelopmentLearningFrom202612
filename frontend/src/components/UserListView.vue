<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Pencil, Search, Trash2, UserPlus, Users, X } from 'lucide-vue-next'
import { fetchUsers } from '../api/attendanceApi'
import { useAppState } from '../composables/useAppState'
import { ERROR_MESSAGES } from '../constants/errorMessages'
import type { User } from '../types/attendance'

const router = useRouter()
const { users, showToast } = useAppState()

const searching = ref(false)
const searchPrefix = ref('')
const displayedUsers = ref<User[]>(users.value)

watch(
  users,
  (next) => {
    if (!searchPrefix.value.trim()) {
      displayedUsers.value = next
    }
  },
  { immediate: true }
)

async function handleSearch() {
  const q = searchPrefix.value.trim()
  if (!q) {
    displayedUsers.value = users.value
    return
  }
  searching.value = true
  try {
    displayedUsers.value = await fetchUsers(q)
  } catch (err) {
    showToast(
      err instanceof Error ? err.message : ERROR_MESSAGES.FETCH_USERS_FAILED,
      'error'
    )
  } finally {
    searching.value = false
  }
}

function clearSearch() {
  searchPrefix.value = ''
  displayedUsers.value = users.value
}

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
          <span class="count-pill">{{ displayedUsers.length }} 名</span>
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
        <button class="search-btn" type="submit" :disabled="searching">
          {{ searching ? '検索中...' : '検索' }}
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
            <tr v-if="displayedUsers.length === 0">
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
</style>
