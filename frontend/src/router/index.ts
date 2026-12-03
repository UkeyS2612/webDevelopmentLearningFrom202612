import { createRouter, createWebHistory } from 'vue-router'
import { setUnauthorizedHandler } from '../api/attendanceApi'
import AttendanceView from '../components/AttendanceView.vue'
import LoginView from '../components/LoginView.vue'
import UserCreateView from '../components/UserCreateView.vue'
import UserDeleteView from '../components/UserDeleteView.vue'
import UserEditView from '../components/UserEditView.vue'
import UserListView from '../components/UserListView.vue'
import { useAppState } from '../composables/useAppState'

/**
 * アプリケーションの画面ルーティング定義と認証・権限ガード。
 *
 * meta フラグの役割:
 * - `guestOnly`: 未ログイン時のみアクセス可（ログイン済みなら勤務表へリダイレクト）
 * - `requiresAuth`: ログイン必須（未ログインならログイン画面へリダイレクト）
 * - `requiresAdmin`: 管理者権限（canViewAll）必須（一般権限なら勤務表へリダイレクト）
 */
const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { guestOnly: true },
    },
    {
      path: '/',
      name: 'attendance',
      component: AttendanceView,
      meta: { requiresAuth: true },
    },
    {
      path: '/users',
      name: 'user-list',
      component: UserListView,
      meta: { requiresAuth: true, requiresAdmin: true },
    },
    {
      path: '/users/new',
      name: 'user-create',
      component: UserCreateView,
      meta: { requiresAuth: true, requiresAdmin: true },
    },
    {
      path: '/users/:id/edit',
      name: 'user-edit',
      component: UserEditView,
      meta: { requiresAuth: true, requiresAdmin: true },
    },
    {
      path: '/users/:id/delete',
      name: 'user-delete',
      component: UserDeleteView,
      meta: { requiresAuth: true, requiresAdmin: true },
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/',
    },
  ],
})

// 画面遷移前のグローバルガード：
// 初回アクセス時に ensureAuthChecked() で `/api/auth/me` を確認し、
// ログイン済みなら社員一覧・権限グループ等の初期データ読み込みまで完了させてから遷移可否を判定する
router.beforeEach(async (to) => {
  const { ensureAuthChecked, loggedInUser, canViewAll } = useAppState()
  await ensureAuthChecked()

  if (to.meta.requiresAuth && !loggedInUser.value) {
    return { name: 'login' }
  }
  if (to.meta.guestOnly && loggedInUser.value) {
    return { name: 'attendance' }
  }
  if (to.meta.requiresAdmin && !canViewAll.value) {
    return { name: 'attendance' }
  }
  return true
})

// API 通信層（attendanceApi.ts）で 401（セッション切れ）を検知した際のコールバックを登録する。
// API 層から router を直接 import すると循環参照になりやすいため、コールバック登録方式で疎結合にしている。
setUnauthorizedHandler(() => {
  const { clearSessionState } = useAppState()
  clearSessionState()
  if (router.currentRoute.value.name !== 'login') {
    router.replace({ name: 'login' })
  }
})

export default router
