<script setup lang="ts">
/**
 * 社員新規登録画面（管理者専用）。
 * 入力フォームから社員を作成し、グローバル社員一覧を再取得する。
 */
import { reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowLeft, Save, UserPlus } from 'lucide-vue-next'
import { createUser } from '../api/attendanceApi'
import { useAppState } from '../composables/useAppState'
import { ERROR_MESSAGES } from '../constants/errorMessages'

const router = useRouter()
const { roleGroups, handleUsersUpdated, showToast } = useAppState()

const saving = ref(false)

const defaultRoleGroupId = () =>
  roleGroups.value.find((rg) => rg.code === 'GENERAL')?.id ?? roleGroups.value[0]?.id ?? 0

const form = reactive({
  name: '',
  nameKana: '',
  loginId: '',
  password: '',
  roleGroupId: defaultRoleGroupId(),
})

watch(
  roleGroups,
  () => {
    if (!form.roleGroupId) {
      form.roleGroupId = defaultRoleGroupId()
    }
  },
  { immediate: true }
)

function resetForm() {
  form.name = ''
  form.nameKana = ''
  form.loginId = ''
  form.password = ''
  form.roleGroupId = defaultRoleGroupId()
}

/** 社員登録APIを呼び出し、成功後に一覧キャッシュを更新してフォームを初期化する */
async function handleCreate() {
  saving.value = true
  try {
    await createUser({
      name: form.name,
      nameKana: form.nameKana,
      loginId: form.loginId,
      password: form.password,
      roleGroupId: form.roleGroupId,
    })
    showToast(`${form.name} を登録しました`, 'success')
    await handleUsersUpdated()
    resetForm()
  } catch (err) {
    showToast(
      err instanceof Error ? err.message : ERROR_MESSAGES.USER_SAVE_FAILED,
      'error'
    )
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <main class="create-wrap">
    <section class="panel">
      <div class="panel-header">
        <div class="panel-title">
          <UserPlus :size="18" />
          <h2>ユーザー登録</h2>
        </div>
        <button class="back-btn" type="button" @click="router.push({ name: 'user-list' })">
          <ArrowLeft :size="14" />
          <span>一覧へ戻る</span>
        </button>
      </div>

      <form class="user-form" @submit.prevent="handleCreate">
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
          <span>ふりがな（ひらがな）</span>
          <input
            v-model="form.nameKana"
            type="text"
            placeholder="例: やまだたろう"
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
            <option v-for="rg in roleGroups" :key="rg.id" :value="rg.id">
              {{ rg.name }}（{{ rg.canViewAll ? '全体閲覧' : '本人のみ' }}）
            </option>
          </select>
        </label>

        <label class="field">
          <span>パスワード</span>
          <input
            v-model="form.password"
            type="password"
            placeholder="パスワードを入力"
            required
          />
          <p class="password-warning">注意：登録後はパスワードを確認することはできません</p>
        </label>

        <div class="form-actions">
          <button class="primary-btn" type="submit" :disabled="saving">
            <Save :size="16" />
            <span>{{ saving ? '登録中...' : '登録する' }}</span>
          </button>
        </div>
      </form>
    </section>
  </main>
</template>

<style scoped>
.create-wrap {
  max-width: 560px;
}

.panel {
  background: var(--surface-solid);
  border: 1px solid var(--border);
  border-radius: 18px;
  padding: 24px;
  box-shadow: var(--shadow-sm);
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
}

.back-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 11px;
  border-radius: 9px;
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--text-primary);
  font-size: 12px;
  font-weight: 600;
  font-family: inherit;
  cursor: pointer;
}

.back-btn:hover {
  border-color: var(--border-strong);
  color: var(--accent);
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

.user-form {
  display: flex;
  flex-direction: column;
  gap: 15px;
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

.form-actions {
  margin-top: 6px;
}

.primary-btn {
  width: 100%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 12px 16px;
  border-radius: 10px;
  border: none;
  background: linear-gradient(135deg, var(--accent), #6366f1);
  color: #ffffff;
  font-size: 14px;
  font-weight: 700;
  font-family: inherit;
  cursor: pointer;
}

.primary-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.password-warning {
  margin: 4px 0 0;
  font-size: 12px;
  font-weight: 700;
  color: #dc2626;
}
</style>
