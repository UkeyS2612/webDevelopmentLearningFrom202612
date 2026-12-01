<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { Plus, Save, Search, Trash2, UserPlus, Users, X } from 'lucide-vue-next'
import { createUser, deleteUser, fetchUsers, updateUser } from '../api/attendanceApi'
import { ERROR_MESSAGES } from '../constants/errorMessages'
import type { RoleGroup, User } from '../types/attendance'

const props = defineProps<{
  users: User[]
  roleGroups: RoleGroup[]
}>()

const emit = defineEmits<{
  (e: 'updated'): Promise<void> | void
  (e: 'toast', message: string, type?: 'success' | 'error'): void
}>()

const saving = ref(false)
const searching = ref(false)
const searchPrefix = ref('')
const displayedUsers = ref<User[]>(props.users)

const defaultRoleGroupId = () =>
  props.roleGroups.find((rg) => rg.code === 'GENERAL')?.id ?? props.roleGroups[0]?.id ?? 0

const form = reactive<{
  id?: number
  name: string
  loginId: string
  password: string
  roleGroupId: number
}>({
  id: undefined,
  name: '',
  loginId: '',
  password: '',
  roleGroupId: defaultRoleGroupId(),
})

watch(
  () => props.roleGroups,
  () => {
    if (!form.id && !form.roleGroupId) {
      form.roleGroupId = defaultRoleGroupId()
    }
  },
  { immediate: true }
)

watch(
  () => props.users,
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
    displayedUsers.value = props.users
    return
  }
  searching.value = true
  try {
    displayedUsers.value = await fetchUsers(q)
  } catch (err) {
    emit(
      'toast',
      err instanceof Error ? err.message : ERROR_MESSAGES.FETCH_USERS_FAILED,
      'error'
    )
  } finally {
    searching.value = false
  }
}

function clearSearch() {
  searchPrefix.value = ''
  displayedUsers.value = props.users
}
function selectUser(u: User) {
  form.id = u.id
  form.name = u.name
  form.loginId = u.loginId
  form.password = ''
  form.roleGroupId = u.roleGroupId
}

function resetForm() {
  form.id = undefined
  form.name = ''
  form.loginId = ''
  form.password = ''
  form.roleGroupId = defaultRoleGroupId()
}

async function handleSave() {
  saving.value = true
  try {
    const isUpdate = Boolean(form.id)
    if (isUpdate && form.id) {
      await updateUser(form.id, {
        name: form.name,
        loginId: form.loginId,
        password: form.password || undefined,
        roleGroupId: form.roleGroupId,
      })
      emit('toast', `${form.name} の社員情報を更新しました`, 'success')
    } else {
      await createUser({
        name: form.name,
        loginId: form.loginId,
        password: form.password,
        roleGroupId: form.roleGroupId,
      })
      emit('toast', `${form.name} を社員マスターに登録しました`, 'success')
    }
    await emit('updated')
    if (searchPrefix.value.trim()) {
      await handleSearch()
    }
    resetForm()
  } catch (err) {
    emit(
      'toast',
      err instanceof Error ? err.message : ERROR_MESSAGES.USER_SAVE_FAILED,
      'error'
    )
  } finally {
    saving.value = false
  }
}

async function handleDelete() {
  if (!form.id) return
  saving.value = true
  try {
    const targetName = form.name
    await deleteUser(form.id)
    emit('toast', `${targetName} を削除しました`, 'success')
    await emit('updated')
    if (searchPrefix.value.trim()) {
      await handleSearch()
    }
    resetForm()
  } catch (err) {
    emit(
      'toast',
      err instanceof Error ? err.message : ERROR_MESSAGES.USER_DELETE_FAILED,
      'error'
    )
  } finally {
    saving.value = false
  }
}

function formatCreatedAt(val?: string): string {
  if (!val) return '—'
  return val.slice(0, 10)
}
</script>

<template>
  <main class="user-master-grid">
    <!-- Left: Employee Table -->
    <section class="panel">
      <div class="panel-header">
        <div class="panel-title">
          <Users :size="18" />
          <h2>社員一覧</h2>
        </div>
        <span class="count-pill">{{ displayedUsers.length }} 名</span>
      </div>

      <form class="search-bar" @submit.prevent="handleSearch">
        <div class="search-input-wrap">
          <Search :size="15" class="search-icon" />
          <input
            v-model="searchPrefix"
            type="text"
            placeholder="氏名の先頭2文字で検索（HMAC）"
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
              <th>ログインID</th>
              <th>権限</th>
              <th>登録日</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="displayedUsers.length === 0">
              <td colspan="5" class="empty-row">該当する社員がいません</td>
            </tr>
            <tr
              v-for="u in displayedUsers"
              :key="u.id"
              :class="{ selected: form.id === u.id }"
              @click="selectUser(u)"
            >
              <td class="mono">{{ u.id }}</td>
              <td class="name-cell">{{ u.name }}</td>
              <td class="mono">{{ u.loginId }}</td>
              <td>
                <span class="role-badge" :class="u.canViewAll ? 'role-admin' : 'role-general'">
                  {{ u.roleGroupName }}
                </span>
              </td>
              <td class="mono">{{ formatCreatedAt(u.createdAt) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- Right: Form -->
    <section class="panel">
      <div class="panel-header">
        <div class="panel-title">
          <UserPlus :size="18" />
          <h2>{{ form.id ? '社員情報の編集' : '新規社員の登録' }}</h2>
        </div>
        <button v-if="form.id" class="clear-btn" type="button" @click="resetForm">
          <Plus :size="14" />
          <span>新規登録へ</span>
        </button>
      </div>

      <form class="user-form" @submit.prevent="handleSave">
        <label class="field">
          <span>氏名</span>
          <input
            v-model="form.name"
            type="text"
            placeholder="例: 山田 太郎"
            required
          />
        </label>

        <label class="field">
          <span>ログインID</span>
          <input
            v-model="form.loginId"
            type="text"
            placeholder="例: yamada"
            required
          />
        </label>

        <label class="field">
          <span>権限グループ</span>
          <select v-model="form.roleGroupId" required>
            <option v-for="rg in props.roleGroups" :key="rg.id" :value="rg.id">
              {{ rg.name }}（{{ rg.canViewAll ? '全体閲覧' : '本人のみ' }}）
            </option>
          </select>
        </label>

        <label class="field">
          <span>
            パスワード
            <small v-if="form.id" class="hint-inline">（変更する場合のみ入力）</small>
          </span>
          <input
            v-model="form.password"
            type="password"
            :placeholder="form.id ? '空欄のままなら変更しません' : 'パスワードを入力'"
            :required="!form.id"
          />
        </label>

        <div class="form-actions">
          <button class="primary-btn" type="submit" :disabled="saving">
            <Save :size="16" />
            <span>{{ form.id ? '更新する' : '登録する' }}</span>
          </button>

          <button
            v-if="form.id"
            class="danger-btn"
            type="button"
            :disabled="saving"
            @click="handleDelete"
          >
            <Trash2 :size="16" />
            <span>削除</span>
          </button>
        </div>
      </form>
    </section>
  </main>
</template>

<style scoped>
.user-master-grid {
  display: grid;
  grid-template-columns: 1.35fr 1fr;
  gap: 20px;
  align-items: start;
}

@media (max-width: 960px) {
  .user-master-grid {
    grid-template-columns: 1fr;
  }
}

.panel {
  background: var(--surface-solid);
  border: 1px solid var(--border);
  border-radius: 18px;
  padding: 20px;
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

.clear-btn {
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

.clear-btn:hover {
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

.user-table tbody tr {
  cursor: pointer;
  transition: background 0.12s;
}

.user-table tbody tr:hover {
  background: var(--accent-soft);
}

.user-table tbody tr.selected {
  background: var(--accent-soft);
}

.name-cell {
  font-weight: 700;
}

.user-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field > span {
  font-size: 12px;
  font-weight: 700;
  color: var(--text-secondary);
}

.hint-inline {
  font-weight: 500;
  color: var(--text-secondary);
}

.field input,
.field select {
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--surface);
  font-size: 14px;
  font-family: inherit;
  color: var(--text-primary);
  outline: none;
}

.field input:focus,
.field select:focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px var(--accent-soft);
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

.form-actions {
  display: flex;
  gap: 10px;
  margin-top: 6px;
}

.primary-btn {
  flex: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 11px 16px;
  border-radius: 10px;
  border: none;
  background: linear-gradient(135deg, var(--accent), #6366f1);
  color: #ffffff;
  font-size: 13px;
  font-weight: 700;
  font-family: inherit;
  cursor: pointer;
}

.primary-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.danger-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 11px 14px;
  border-radius: 10px;
  border: 1px solid #fecdd3;
  background: #fff1f2;
  color: #be123c;
  font-size: 13px;
  font-weight: 700;
  font-family: inherit;
  cursor: pointer;
}

.danger-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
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
  padding: 8px 30px 8px 34px;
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
  padding: 8px 14px;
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

.empty-row {
  text-align: center;
  color: var(--text-secondary);
  padding: 20px !important;
}
</style>
