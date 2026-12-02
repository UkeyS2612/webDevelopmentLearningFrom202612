<script setup lang="ts">
/**
 * 社員削除確認画面（管理者専用）。
 * 対象社員のプレビューを表示し、削除実行後は社員一覧画面へ戻る。
 */
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { AlertTriangle, ArrowLeft, Trash2 } from 'lucide-vue-next'
import { deleteUser } from '../api/attendanceApi'
import { useAppState } from '../composables/useAppState'
import { ERROR_MESSAGES } from '../constants/errorMessages'
import type { User } from '../types/attendance'

const route = useRoute()
const router = useRouter()
const { users, handleUsersUpdated, showToast } = useAppState()

const deleting = ref(false)
const routeId = computed(() => {
  const n = Number(route.params.id)
  return Number.isFinite(n) && n > 0 ? n : null
})
const targetUserId = ref<number | null>(routeId.value ?? users.value[0]?.id ?? null)

watch(routeId, (val) => {
  if (val) {
    targetUserId.value = val
  }
})

watch(
  users,
  (list) => {
    if (list.length === 0) {
      targetUserId.value = null
      return
    }
    if (!targetUserId.value || !list.some((u) => u.id === targetUserId.value)) {
      targetUserId.value = list[0].id
    }
  },
  { immediate: true }
)

const targetUser = computed<User | null>(
  () => users.value.find((u) => u.id === targetUserId.value) ?? null
)

/** 選択中の社員を削除し、一覧キャッシュを更新してユーザー一覧へ遷移する */
async function handleDelete() {
  if (!targetUser.value) return
  deleting.value = true
  try {
    const name = targetUser.value.name
    await deleteUser(targetUser.value.id)
    showToast(`${name} を削除しました`, 'success')
    await handleUsersUpdated()
    await router.push({ name: 'user-list' })
  } catch (err) {
    showToast(
      err instanceof Error ? err.message : ERROR_MESSAGES.USER_DELETE_FAILED,
      'error'
    )
  } finally {
    deleting.value = false
  }
}
</script>

<template>
  <main class="delete-wrap">
    <section class="panel">
      <div class="panel-header">
        <div class="panel-title">
          <Trash2 :size="18" />
          <h2>ユーザー削除</h2>
        </div>
        <button class="back-btn" type="button" @click="router.push({ name: 'user-list' })">
          <ArrowLeft :size="14" />
          <span>一覧へ戻る</span>
        </button>
      </div>

      <label class="field">
        <span>削除対象ユーザー</span>
        <select v-model="targetUserId">
          <option v-for="u in users" :key="u.id" :value="u.id">
            ID:{{ u.id }} / {{ u.name }} ({{ u.loginId }})
          </option>
        </select>
      </label>

      <div v-if="targetUser" class="preview-card">
        <div class="preview-row">
          <span>ID</span>
          <strong class="mono">{{ targetUser.id }}</strong>
        </div>
        <div class="preview-row">
          <span>氏名</span>
          <strong>{{ targetUser.name }}</strong>
        </div>
        <div class="preview-row">
          <span>ログインID</span>
          <strong class="mono">{{ targetUser.loginId }}</strong>
        </div>
        <div class="preview-row">
          <span>権限グループ</span>
          <strong>{{ targetUser.roleGroupName }}</strong>
        </div>
      </div>

      <div class="warn-box">
        <AlertTriangle :size="16" />
        <span>勤怠データが登録されているユーザー、および最後の1名は削除できません。</span>
      </div>

      <button
        class="danger-btn"
        type="button"
        :disabled="deleting || !targetUser"
        @click="handleDelete"
      >
        <Trash2 :size="16" />
        <span>{{ deleting ? '削除中...' : 'このユーザーを削除する' }}</span>
      </button>
    </section>
  </main>
</template>

<style scoped>
.delete-wrap {
  max-width: 560px;
}

.panel {
  background: var(--surface-solid);
  border: 1px solid var(--border);
  border-radius: 18px;
  padding: 24px;
  box-shadow: var(--shadow-sm);
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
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
  color: #be123c;
}

.panel-title h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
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

.field select {
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--surface);
  font-size: 14px;
  font-family: inherit;
  color: var(--text-primary);
}

.preview-card {
  padding: 14px;
  border-radius: 12px;
  background: var(--surface);
  border: 1px solid var(--border);
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.preview-row {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
}

.preview-row span {
  color: var(--text-secondary);
}

.warn-box {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 10px;
  background: #fffbeb;
  border: 1px solid #fde68a;
  color: #92400e;
  font-size: 12px;
  font-weight: 600;
}

.danger-btn {
  width: 100%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 12px 16px;
  border-radius: 10px;
  border: 1px solid #fecdd3;
  background: #be123c;
  color: #ffffff;
  font-size: 14px;
  font-weight: 700;
  font-family: inherit;
  cursor: pointer;
}

.danger-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>
