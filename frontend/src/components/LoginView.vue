<script setup lang="ts">
import { ref } from 'vue'
import { Clock, KeyRound, LogIn, User as UserIcon } from 'lucide-vue-next'
import { login } from '../api/attendanceApi'
import { ERROR_MESSAGES } from '../constants/errorMessages'
import type { User } from '../types/attendance'

const emit = defineEmits<{
  (e: 'logged-in', user: User): void
}>()

const loginId = ref('')
const password = ref('')
const submitting = ref(false)
const errorMessage = ref<string | null>(null)

async function handleSubmit() {
  errorMessage.value = null
  submitting.value = true
  try {
    const user = await login({
      loginId: loginId.value,
      password: password.value,
    })
    emit('logged-in', user)
  } catch (err) {
    errorMessage.value = err instanceof Error ? err.message : ERROR_MESSAGES.LOGIN_FAILED
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-shell">
    <div class="login-card">
      <div class="login-brand">
        <div class="login-logo">
          <Clock :size="22" />
        </div>
        <div>
          <h1>KINTAI</h1>
          <p>勤怠管理システム ログイン</p>
        </div>
      </div>

      <form class="login-form" @submit.prevent="handleSubmit">
        <div v-if="errorMessage" class="login-error">
          {{ errorMessage }}
        </div>

        <label class="login-field">
          <span>ログインID</span>
          <div class="input-with-icon">
            <UserIcon :size="16" class="field-icon" />
            <input
              v-model="loginId"
              type="text"
              autocomplete="username"
              placeholder="例: admin"
              required
            />
          </div>
        </label>

        <label class="login-field">
          <span>パスワード</span>
          <div class="input-with-icon">
            <KeyRound :size="16" class="field-icon" />
            <input
              v-model="password"
              type="password"
              autocomplete="current-password"
              placeholder="パスワードを入力"
              required
            />
          </div>
        </label>

        <button class="login-submit" type="submit" :disabled="submitting">
          <LogIn :size="16" />
          <span>{{ submitting ? 'ログイン中...' : 'ログイン' }}</span>
        </button>
      </form>

      <div class="login-hint">
        初期アカウント: <code>admin</code> / <code>user</code>（初期パスワード: <code>pass1234</code>）
      </div>
    </div>
  </div>
</template>

<style scoped>
.login-shell {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 24px;
}

.login-card {
  width: 100%;
  max-width: 420px;
  background: var(--surface-solid);
  border: 1px solid var(--border);
  border-radius: 22px;
  padding: 30px 28px;
  box-shadow: var(--shadow-md);
}

.login-brand {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 24px;
}

.login-logo {
  width: 44px;
  height: 44px;
  border-radius: 14px;
  background: linear-gradient(135deg, var(--accent), #6366f1);
  color: #ffffff;
  display: grid;
  place-items: center;
  box-shadow: 0 8px 18px rgba(79, 70, 229, 0.25);
}

.login-brand h1 {
  margin: 0;
  font-size: 22px;
  font-weight: 800;
  letter-spacing: 0.04em;
}

.login-brand p {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--text-secondary);
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.login-error {
  padding: 10px 12px;
  border-radius: 10px;
  background: #fff1f2;
  border: 1px solid #fecdd3;
  color: #be123c;
  font-size: 13px;
  font-weight: 600;
}

.login-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.login-field > span {
  font-size: 12px;
  font-weight: 700;
  color: var(--text-secondary);
}

.input-with-icon {
  position: relative;
  display: flex;
  align-items: center;
}

.field-icon {
  position: absolute;
  left: 12px;
  color: var(--text-secondary);
  pointer-events: none;
}

.input-with-icon input {
  width: 100%;
  padding: 11px 12px 11px 38px;
  border-radius: 12px;
  border: 1px solid var(--border);
  background: var(--surface);
  font-size: 14px;
  font-family: inherit;
  color: var(--text-primary);
  outline: none;
  transition: border-color 0.15s, box-shadow 0.15s;
}

.input-with-icon input:focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px var(--accent-soft);
}

.login-submit {
  margin-top: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 12px 16px;
  border-radius: 12px;
  border: none;
  background: linear-gradient(135deg, var(--accent), #6366f1);
  color: #ffffff;
  font-size: 14px;
  font-weight: 700;
  font-family: inherit;
  cursor: pointer;
  box-shadow: 0 8px 18px rgba(79, 70, 229, 0.25);
  transition: opacity 0.15s, transform 0.1s;
}

.login-submit:hover:not(:disabled) {
  opacity: 0.94;
}

.login-submit:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.login-hint {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid var(--border);
  font-size: 12px;
  color: var(--text-secondary);
  text-align: center;
}

.login-hint code {
  background: var(--accent-soft);
  color: var(--accent);
  padding: 2px 6px;
  border-radius: 6px;
  font-weight: 600;
}
</style>
