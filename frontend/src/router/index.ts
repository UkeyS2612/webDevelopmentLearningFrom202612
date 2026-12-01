import { createRouter, createWebHistory } from 'vue-router'
import { setUnauthorizedHandler } from '../api/attendanceApi'
import AttendanceView from '../components/AttendanceView.vue'
import LoginView from '../components/LoginView.vue'
import RoleGroupMasterView from '../components/RoleGroupMasterView.vue'
import UserCreateView from '../components/UserCreateView.vue'
import UserDeleteView from '../components/UserDeleteView.vue'
import UserEditView from '../components/UserEditView.vue'
import UserListView from '../components/UserListView.vue'
import { useAppState } from '../composables/useAppState'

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
      path: '/role-groups',
      name: 'role-groups',
      component: RoleGroupMasterView,
      meta: { requiresAuth: true, requiresAdmin: true },
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/',
    },
  ],
})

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

setUnauthorizedHandler(() => {
  const { clearSessionState } = useAppState()
  clearSessionState()
  if (router.currentRoute.value.name !== 'login') {
    router.replace({ name: 'login' })
  }
})

export default router
