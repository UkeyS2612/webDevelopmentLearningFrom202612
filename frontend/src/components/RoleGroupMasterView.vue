<script setup lang="ts">
/**
 * 権限グループマスタ管理画面（管理者専用）。
 * 左側の一覧からグループを選択し、右側フォームで新規作成・更新・削除を行う。
 */
import { computed, reactive, ref } from 'vue'
import { Plus, Save, Shield, ShieldCheck, Trash2 } from 'lucide-vue-next'
import {
  createRoleGroup,
  deleteRoleGroup,
  updateRoleGroup,
} from '../api/attendanceApi'
import { useAppState } from '../composables/useAppState'
import { ERROR_MESSAGES } from '../constants/errorMessages'
import type { RoleGroup } from '../types/attendance'

const { roleGroups, handleRoleGroupsUpdated, showToast } = useAppState()

const saving = ref(false)
const form = reactive<{
  id?: number
  code: string
  name: string
  canViewAll: boolean
}>({
  id: undefined,
  code: '',
  name: '',
  canViewAll: false,
})

const isProtectedCode = computed(() =>
  form.code === 'ADMIN' || form.code === 'GENERAL'
)

/** 選択した権限グループを編集フォームへ読み込む */
function selectRoleGroup(rg: RoleGroup) {
  form.id = rg.id
  form.code = rg.code
  form.name = rg.name
  form.canViewAll = rg.canViewAll
}

/** フォームを新規作成モードへリセットする */
function resetForm() {
  form.id = undefined
  form.code = ''
  form.name = ''
  form.canViewAll = false
}

/** 権限グループを登録または更新し、アプリ全体の権限グループ一覧を更新する */
async function handleSave() {
  saving.value = true
  try {
    const isUpdate = Boolean(form.id)
    if (isUpdate && form.id) {
      await updateRoleGroup(form.id, {
        code: form.code,
        name: form.name,
        canViewAll: form.canViewAll,
      })
      showToast(`権限グループ「${form.name}」を更新しました`, 'success')
    } else {
      await createRoleGroup({
        code: form.code,
        name: form.name,
        canViewAll: form.canViewAll,
      })
      showToast(`権限グループ「${form.name}」を登録しました`, 'success')
    }
    await handleRoleGroupsUpdated()
    resetForm()
  } catch (err) {
    showToast(
      err instanceof Error ? err.message : ERROR_MESSAGES.ROLE_GROUP_SAVE_FAILED,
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
    await deleteRoleGroup(form.id)
    showToast(`権限グループ「${targetName}」を削除しました`, 'success')
    await handleRoleGroupsUpdated()
    resetForm()
  } catch (err) {
    showToast(
      err instanceof Error ? err.message : ERROR_MESSAGES.ROLE_GROUP_DELETE_FAILED,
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
  <main class="role-master-grid">
    <!-- Left: Role Group Table -->
    <section class="panel">
      <div class="panel-header">
        <div class="panel-title">
          <Shield :size="18" />
          <h2>権限グループ一覧</h2>
        </div>
        <span class="count-pill">{{ roleGroups.length }} 件</span>
      </div>

      <div class="table-wrap">
        <table class="role-table">
          <thead>
            <tr>
              <th>ID</th>
              <th>コード</th>
              <th>名称</th>
              <th>閲覧範囲</th>
              <th>登録日</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="rg in roleGroups"
              :key="rg.id"
              :class="{ selected: form.id === rg.id }"
              @click="selectRoleGroup(rg)"
            >
              <td class="mono">{{ rg.id }}</td>
              <td class="mono">{{ rg.code }}</td>
              <td class="name-cell">{{ rg.name }}</td>
              <td>
                <span class="scope-badge" :class="rg.canViewAll ? 'scope-all' : 'scope-self'">
                  {{ rg.canViewAll ? '全体閲覧' : '本人のみ' }}
                </span>
              </td>
              <td class="mono">{{ formatCreatedAt(rg.createdAt) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- Right: Form -->
    <section class="panel">
      <div class="panel-header">
        <div class="panel-title">
          <ShieldCheck :size="18" />
          <h2>{{ form.id ? '権限グループの編集' : '新規権限グループの登録' }}</h2>
        </div>
        <button v-if="form.id" class="clear-btn" type="button" @click="resetForm">
          <Plus :size="14" />
          <span>新規登録へ</span>
        </button>
      </div>

      <form class="role-form" @submit.prevent="handleSave">
        <label class="field">
          <span>コード</span>
          <input
            v-model="form.code"
            type="text"
            placeholder="例: MANAGER"
            :disabled="isProtectedCode"
            required
          />
        </label>

        <label class="field">
          <span>権限グループ名</span>
          <input
            v-model="form.name"
            type="text"
            placeholder="例: 上長"
            required
          />
        </label>

        <label class="checkbox-field">
          <input
            v-model="form.canViewAll"
            type="checkbox"
            :disabled="isProtectedCode"
          />
          <span>全社員の勤務表・マスターを閲覧・管理できる</span>
        </label>

        <div class="form-actions">
          <button class="primary-btn" type="submit" :disabled="saving">
            <Save :size="16" />
            <span>{{ form.id ? '更新する' : '登録する' }}</span>
          </button>

          <button
            v-if="form.id && !isProtectedCode"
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
.role-master-grid {
  display: grid;
  grid-template-columns: 1.35fr 1fr;
  gap: 20px;
  align-items: start;
}

@media (max-width: 960px) {
  .role-master-grid {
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

.table-wrap {
  overflow-x: auto;
}

.role-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.role-table th {
  text-align: left;
  font-size: 11px;
  font-weight: 700;
  color: var(--text-secondary);
  padding: 10px 12px;
  border-bottom: 1px solid var(--border);
}

.role-table td {
  padding: 12px;
  border-bottom: 1px solid var(--border);
}

.role-table tbody tr {
  cursor: pointer;
  transition: background 0.12s;
}

.role-table tbody tr:hover,
.role-table tbody tr.selected {
  background: var(--accent-soft);
}

.name-cell {
  font-weight: 700;
}

.scope-badge {
  display: inline-block;
  font-size: 11px;
  font-weight: 700;
  padding: 3px 9px;
  border-radius: 999px;
}

.scope-all {
  background: #e0e7ff;
  color: #3730a3;
}

.scope-self {
  background: #f1f5f9;
  color: #475569;
}

.role-form {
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

.field input:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

.checkbox-field {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
  cursor: pointer;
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
</style>
