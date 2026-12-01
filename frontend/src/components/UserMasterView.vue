<script setup lang="ts">
import { reactive, ref } from 'vue'
import { Plus, Save, Trash2, UserPlus, Users } from 'lucide-vue-next'
import { createUser, deleteUser, updateUser } from '../api/attendanceApi'
import { ERROR_MESSAGES } from '../constants/errorMessages'
import type { User } from '../types/attendance'

const props = defineProps<{
  users: User[]
}>()

const emit = defineEmits<{
  (e: 'updated'): Promise<void> | void
  (e: 'toast', message: string, type?: 'success' | 'error'): void
}>()

const saving = ref(false)
const form = reactive<{
  id?: number
  name: string
  loginId: string
  password: string
}>({
  id: undefined,
  name: '',
  loginId: '',
  password: '',
})

function selectUser(u: User) {
  form.id = u.id
  form.name = u.name
  form.loginId = u.loginId
  form.password = ''
}

function resetForm() {
  form.id = undefined
  form.name = ''
  form.loginId = ''
  form.password = ''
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
      })
      emit('toast', `${form.name} の社員情報を更新しました`, 'success')
    } else {
      await createUser({
        name: form.name,
        loginId: form.loginId,
        password: form.password,
      })
      emit('toast', `${form.name} を社員マスターに登録しました`, 'success')
    }
    await emit('updated')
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
        <span class="count-pill">{{ props.users.length }} 名</span>
      </div>

      <div class="table-wrap">
        <table class="user-table">
          <thead>
            <tr>
              <th>ID</th>
              <th>氏名</th>
              <th>ログインID</th>
              <th>登録日</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="u in props.users"
              :key="u.id"
              :class="{ selected: form.id === u.id }"
              @click="selectUser(u)"
            >
              <td class="mono">{{ u.id }}</td>
              <td class="name-cell">{{ u.name }}</td>
              <td class="mono">{{ u.loginId }}</td>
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

.field input {
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--surface);
  font-size: 14px;
  font-family: inherit;
  color: var(--text-primary);
  outline: none;
}

.field input:focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px var(--accent-soft);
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
</style>
