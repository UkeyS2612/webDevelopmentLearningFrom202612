<script setup lang="ts">
/**
 * 社員情報編集画面（管理者専用）。
 * 変更前（左）と変更後（右）の入力欄を並べて部分更新（PATCH）を行う。
 */
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, ArrowRight, Pencil, Save } from 'lucide-vue-next'
import { fetchRoleGroups, fetchUsers, updateUser } from '../api/attendanceApi'
import { useAppState } from '../composables/useAppState'
import type { RoleGroup, User } from '../types/attendance'

const route = useRoute()
const router = useRouter()
const { loggedInUser, refreshCurrentUser, showToast, withLoading } = useAppState()

const users = ref<User[]>([])
const roleGroups = ref<RoleGroup[]>([])
const saving = ref(false)
const routeId = computed(() => {
  const n = Number(route.params.id)
  return Number.isFinite(n) && n > 0 ? n : null
})
const targetUserId = ref<number | null>(routeId.value)

onMounted(async () => {
  const [fetchedUsers, fetchedRoleGroups] = await Promise.all([
    fetchUsers(),
    fetchRoleGroups(),
  ])
  users.value = fetchedUsers
  roleGroups.value = fetchedRoleGroups
})

const afterForm = reactive<{
  name: string
  nameKana: string
  loginId: string
  roleGroupId: number | ''
  password: string
}>({
  name: '',
  nameKana: '',
  loginId: '',
  roleGroupId: '',
  password: '',
})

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

const beforeUser = computed<User | null>(
  () => users.value.find((u) => u.id === targetUserId.value) ?? null
)

const hasAnyChange = computed(() =>
  Boolean(
    afterForm.name.trim() ||
      afterForm.nameKana.trim() ||
      afterForm.loginId.trim() ||
      afterForm.roleGroupId !== '' ||
      afterForm.password
  )
)

function resetAfterForm() {
  afterForm.name = ''
  afterForm.nameKana = ''
  afterForm.loginId = ''
  afterForm.roleGroupId = ''
  afterForm.password = ''
}

watch(targetUserId, () => {
  resetAfterForm()
})

/** 入力された項目のみを PATCH 送信して社員情報を更新する */
async function handleUpdate() {
  if (!beforeUser.value || !hasAnyChange.value) return
  const targetId = beforeUser.value.id
  await withLoading(saving, async () => {
    await updateUser(targetId, {
      name: afterForm.name.trim() || undefined,
      nameKana: afterForm.nameKana.trim() || undefined,
      loginId: afterForm.loginId.trim() || undefined,
      roleGroupId: afterForm.roleGroupId === '' ? undefined : afterForm.roleGroupId,
      password: afterForm.password || undefined,
    })
    showToast(`ID:${targetId} のユーザー情報を修正しました`, 'success')
    users.value = await fetchUsers()
    if (loggedInUser.value?.id === targetId) {
      await refreshCurrentUser()
    }
    resetAfterForm()
  })
}
</script>

<template>
  <main class="edit-container">
    <section class="target-bar panel">
      <div class="target-bar-inner">
        <div class="panel-title">
          <Pencil :size="18" />
          <h2>ユーザー修正</h2>
        </div>
        <div class="target-controls">
          <button class="back-btn" type="button" @click="router.push({ name: 'user-list' })">
            <ArrowLeft :size="14" />
            <span>一覧へ戻る</span>
          </button>
          <div class="target-select-wrap">
            <label for="edit-target-user">対象ユーザー</label>
            <select id="edit-target-user" v-model="targetUserId">
              <option v-for="u in users" :key="u.id" :value="u.id">
                ID:{{ u.id }} / {{ u.name }} ({{ u.loginId }})
              </option>
            </select>
          </div>
        </div>
      </div>
      <p class="target-note">
        右側の「修正後」に入力した項目だけが更新されます。空欄・未選択の項目は現在の値を維持します。
      </p>
    </section>

    <div v-if="beforeUser" class="compare-grid">
      <!-- Left: Before -->
      <section class="panel before-panel">
        <div class="col-badge before-badge">修正前（現在）</div>
        <dl class="before-list">
          <div class="before-item">
            <dt>ID</dt>
            <dd class="mono">{{ beforeUser.id }}</dd>
          </div>
          <div class="before-item">
            <dt>氏名</dt>
            <dd class="strong">{{ beforeUser.name }}</dd>
          </div>
          <div class="before-item">
            <dt>ふりがな</dt>
            <dd>{{ beforeUser.nameKana }}</dd>
          </div>
          <div class="before-item">
            <dt>ログインID</dt>
            <dd class="mono">{{ beforeUser.loginId }}</dd>
          </div>
          <div class="before-item">
            <dt>権限グループ</dt>
            <dd>{{ beforeUser.roleGroupName }}（{{ beforeUser.canViewAll ? '全体閲覧' : '本人のみ' }}）</dd>
          </div>
          <div class="before-item">
            <dt>パスワード</dt>
            <dd class="mono muted">••••••••（ハッシュ化済み）</dd>
          </div>
        </dl>
      </section>

      <!-- Center arrow -->
      <div class="arrow-col" aria-hidden="true">
        <div class="arrow-circle">
          <ArrowRight :size="18" />
        </div>
      </div>

      <!-- Right: After -->
      <section class="panel after-panel">
        <div class="col-badge after-badge">修正後（変更する項目のみ入力）</div>
        <form class="after-form" @submit.prevent="handleUpdate">
          <label class="field">
            <span>
              氏名
              <em v-if="afterForm.name.trim()" class="changed-tag">変更あり</em>
            </span>
            <input
              v-model="afterForm.name"
              type="text"
              placeholder="変更しない場合は空欄"
            />
          </label>

          <label class="field">
            <span>
              ふりがな（ひらがな）
              <em v-if="afterForm.nameKana.trim()" class="changed-tag">変更あり</em>
            </span>
            <input
              v-model="afterForm.nameKana"
              type="text"
              placeholder="変更しない場合は空欄"
            />
          </label>

          <label class="field">
            <span>
              ログインID
              <em v-if="afterForm.loginId.trim()" class="changed-tag">変更あり</em>
            </span>
            <input
              v-model="afterForm.loginId"
              type="text"
              placeholder="変更しない場合は空欄"
            />
          </label>

          <label class="field">
            <span>
              権限グループ
              <em v-if="afterForm.roleGroupId !== ''" class="changed-tag">変更あり</em>
            </span>
            <select v-model="afterForm.roleGroupId">
              <option value="">変更しない</option>
              <option v-for="rg in roleGroups" :key="rg.id" :value="rg.id">
                {{ rg.name }}（{{ rg.canViewAll ? '全体閲覧' : '本人のみ' }}）
              </option>
            </select>
          </label>

          <label class="field">
            <span>
              パスワード
              <em v-if="afterForm.password" class="changed-tag">変更あり</em>
            </span>
            <input
              v-model="afterForm.password"
              type="password"
              placeholder="変更しない場合は空欄"
            />
          </label>

          <button
            class="primary-btn"
            type="submit"
            :disabled="saving || !hasAnyChange"
          >
            <Save :size="16" />
            <span>{{ saving ? '更新中...' : '入力した項目のみ修正する' }}</span>
          </button>
        </form>
      </section>
    </div>
  </main>
</template>

<style scoped>
.edit-container {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.panel {
  background: var(--surface-solid);
  border: 1px solid var(--border);
  border-radius: 18px;
  padding: 20px;
  box-shadow: var(--shadow-sm);
}

.target-bar-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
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

.target-select-wrap {
  display: flex;
  align-items: center;
  gap: 10px;
}

.target-controls {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.back-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 7px 12px;
  border-radius: 10px;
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

.target-select-wrap label {
  font-size: 12px;
  font-weight: 700;
  color: var(--text-secondary);
}

.target-select-wrap select {
  padding: 8px 12px;
  border-radius: 10px;
  border: 1px solid var(--border);
  background: var(--surface);
  font-size: 13px;
  font-weight: 600;
  font-family: inherit;
  color: var(--text-primary);
}

.target-note {
  margin: 10px 0 0;
  font-size: 12px;
  color: var(--text-secondary);
}

.compare-grid {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  gap: 16px;
  align-items: stretch;
}

@media (max-width: 900px) {
  .compare-grid {
    grid-template-columns: 1fr;
  }
  .arrow-col {
    display: none;
  }
}

.col-badge {
  display: inline-block;
  font-size: 11px;
  font-weight: 800;
  padding: 4px 10px;
  border-radius: 999px;
  margin-bottom: 16px;
}

.before-badge {
  background: #f1f5f9;
  color: #475569;
}

.after-badge {
  background: var(--accent-soft);
  color: var(--accent);
}

.before-list {
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.before-item {
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--surface);
  border: 1px solid var(--border);
}

.before-item dt {
  font-size: 11px;
  font-weight: 700;
  color: var(--text-secondary);
  margin-bottom: 3px;
}

.before-item dd {
  margin: 0;
  font-size: 14px;
  color: var(--text-primary);
}

.before-item dd.strong {
  font-weight: 700;
}

.before-item dd.muted {
  color: var(--text-secondary);
  font-size: 12px;
}

.arrow-col {
  display: grid;
  place-items: center;
}

.arrow-circle {
  width: 36px;
  height: 36px;
  border-radius: 999px;
  background: var(--surface-solid);
  border: 1px solid var(--border);
  color: var(--accent);
  display: grid;
  place-items: center;
  box-shadow: var(--shadow-sm);
}

.after-form {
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
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  font-weight: 700;
  color: var(--text-secondary);
}

.changed-tag {
  font-style: normal;
  font-size: 10px;
  font-weight: 700;
  color: #047857;
  background: #d1fae5;
  padding: 1px 7px;
  border-radius: 999px;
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

.primary-btn {
  margin-top: 4px;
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
  opacity: 0.55;
  cursor: not-allowed;
}
</style>
