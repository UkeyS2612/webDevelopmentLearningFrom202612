// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { User } from '../../types/attendance'

const fetchCurrentUserMock = vi.fn()
const logoutMock = vi.fn()

vi.mock('../../api/attendanceApi', async () => {
  const actual = await vi.importActual<typeof import('../../api/attendanceApi')>(
    '../../api/attendanceApi'
  )
  return {
    ...actual,
    fetchCurrentUser: (...args: unknown[]) => fetchCurrentUserMock(...args),
    logout: (...args: unknown[]) => logoutMock(...args),
  }
})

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

describe('useAppState', () => {
  beforeEach(() => {
    vi.resetModules()
    fetchCurrentUserMock.mockReset()
    logoutMock.mockReset()
  })

  it('ensureAuthChecked は初回のみ /api/auth/me を呼び出してログイン状態を確定する', async () => {
    fetchCurrentUserMock.mockResolvedValue(adminUser)

    const { useAppState } = await import('../useAppState')
    const state = useAppState()

    await Promise.all([state.ensureAuthChecked(), state.ensureAuthChecked()])

    expect(fetchCurrentUserMock).toHaveBeenCalledTimes(1)
    expect(state.authChecked.value).toBe(true)
    expect(state.loggedInUser.value).toEqual(adminUser)
    expect(state.canViewAll.value).toBe(true)
  })

  it('handleGlobalError はエラーメッセージをトースト表示する', async () => {
    const { handleGlobalError, useAppState } = await import('../useAppState')
    const state = useAppState()

    handleGlobalError(new Error('通信エラーが発生しました。'))

    expect(state.toastType.value).toBe('error')
    expect(state.toastMessage.value).toBe('通信エラーが発生しました。')
  })

  it('handleLogout でログインユーザーがクリアされる', async () => {
    logoutMock.mockResolvedValue(undefined)
    const { useAppState } = await import('../useAppState')
    const state = useAppState()

    state.loggedInUser.value = adminUser

    await state.handleLogout()

    expect(logoutMock).toHaveBeenCalledTimes(1)
    expect(state.loggedInUser.value).toBeNull()
  })
})
