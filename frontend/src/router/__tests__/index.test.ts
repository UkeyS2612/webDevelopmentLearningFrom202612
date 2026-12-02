// @vitest-environment jsdom
import { ref } from 'vue'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { User } from '../../types/attendance'

const ensureAuthCheckedMock = vi.fn()
const clearSessionStateMock = vi.fn()
const loggedInUserRef = ref<User | null>(null)
const canViewAllRef = ref(false)
let capturedUnauthorizedHandler: (() => void) | null = null

vi.mock('../../composables/useAppState', () => ({
  useAppState: () => ({
    ensureAuthChecked: ensureAuthCheckedMock,
    clearSessionState: clearSessionStateMock,
    loggedInUser: loggedInUserRef,
    canViewAll: canViewAllRef,
  }),
}))

vi.mock('../../api/attendanceApi', () => ({
  setUnauthorizedHandler: (handler: () => void) => {
    capturedUnauthorizedHandler = handler
  },
}))

const generalUser: User = {
  id: 2,
  name: '一般 花子',
  nameKana: 'いっぱんはなこ',
  loginId: 'user',
  roleGroupId: 2,
  roleGroupCode: 'GENERAL',
  roleGroupName: '一般',
  canViewAll: false,
}

const adminUser: User = {
  id: 1,
  name: '管理 太郎',
  nameKana: 'かんりたろう',
  loginId: 'admin',
  roleGroupId: 1,
  roleGroupCode: 'ADMIN',
  roleGroupName: '管理者',
  canViewAll: true,
}

describe('router/index.ts', () => {
  beforeEach(() => {
    vi.resetModules()
    ensureAuthCheckedMock.mockReset()
    ensureAuthCheckedMock.mockResolvedValue(undefined)
    clearSessionStateMock.mockReset()
    loggedInUserRef.value = null
    canViewAllRef.value = false
    capturedUnauthorizedHandler = null
    window.history.replaceState({}, '', '/')
  })

  it('未ログイン時に保護ルートへ遷移すると login へリダイレクトされる', async () => {
    const { default: router } = await import('../index')

    await router.push('/')
    await router.isReady()
    expect(router.currentRoute.value.name).toBe('login')

    await router.push('/users')
    expect(router.currentRoute.value.name).toBe('login')
  })

  it('ログイン済み一般ユーザーが login や管理者専用ルートへ遷移すると attendance へリダイレクトされる', async () => {
    loggedInUserRef.value = generalUser
    canViewAllRef.value = false
    const { default: router } = await import('../index')

    await router.push('/login')
    await router.isReady()
    expect(router.currentRoute.value.name).toBe('attendance')

    await router.push('/users')
    expect(router.currentRoute.value.name).toBe('attendance')
  })

  it('管理者ユーザーは社員管理ルートへ遷移できる', async () => {
    loggedInUserRef.value = adminUser
    canViewAllRef.value = true
    const { default: router } = await import('../index')

    await router.push('/users')
    await router.isReady()
    expect(router.currentRoute.value.name).toBe('user-list')
  })

  it('401 Unauthorized ハンドラが発火するとセッションをクリアして login へ遷移する', async () => {
    loggedInUserRef.value = generalUser
    canViewAllRef.value = false
    const { default: router } = await import('../index')

    await router.push('/')
    await router.isReady()
    expect(router.currentRoute.value.name).toBe('attendance')
    expect(capturedUnauthorizedHandler).not.toBeNull()

    loggedInUserRef.value = null
    capturedUnauthorizedHandler!()
    await new Promise((resolve) => setTimeout(resolve, 0))

    expect(clearSessionStateMock).toHaveBeenCalledTimes(1)
    expect(router.currentRoute.value.name).toBe('login')
  })
})
