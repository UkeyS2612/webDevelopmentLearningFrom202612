// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import LoginView from '../LoginView.vue'

const pushMock = vi.fn()
const handleLoggedInMock = vi.fn()
const loginMock = vi.fn()

vi.mock('vue-router', () => ({
  useRouter: () => ({ push: pushMock }),
}))

vi.mock('../../composables/useAppState', () => ({
  useAppState: () => ({ handleLoggedIn: handleLoggedInMock }),
}))

vi.mock('../../api/attendanceApi', () => ({
  login: (...args: unknown[]) => loginMock(...args),
}))

describe('LoginView.vue', () => {
  beforeEach(() => {
    pushMock.mockReset()
    handleLoggedInMock.mockReset()
    loginMock.mockReset()
  })

  it('ログイン成功時に認証API・初期データ読込を呼び出し勤務表画面へ遷移する', async () => {
    const fakeUser = {
      id: 1,
      name: '管理 太郎',
      nameKana: 'かんりたろう',
      loginId: 'admin',
      roleGroupId: 1,
      roleGroupCode: 'ADMIN',
      roleGroupName: '管理者',
      canViewAll: true,
    }
    loginMock.mockResolvedValue(fakeUser)
    handleLoggedInMock.mockResolvedValue(undefined)

    const wrapper = mount(LoginView)
    await wrapper.find('input[autocomplete="username"]').setValue('admin')
    await wrapper.find('input[autocomplete="current-password"]').setValue('pass1234')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(loginMock).toHaveBeenCalledWith({
      loginId: 'admin',
      password: 'pass1234',
    })
    expect(handleLoggedInMock).toHaveBeenCalledWith(fakeUser)
    expect(pushMock).toHaveBeenCalledWith({ name: 'attendance' })
    expect(wrapper.find('.login-error').exists()).toBe(false)
  })

  it('ログイン失敗時に画面内のエラー表示領域へエラーメッセージを表示する', async () => {
    loginMock.mockRejectedValue(new Error('ログインIDまたはパスワードが正しくありません。'))

    const wrapper = mount(LoginView)
    await wrapper.find('input[autocomplete="username"]').setValue('admin')
    await wrapper.find('input[autocomplete="current-password"]').setValue('wrong')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(wrapper.find('.login-error').exists()).toBe(true)
    expect(wrapper.find('.login-error').text()).toContain(
      'ログインIDまたはパスワードが正しくありません。'
    )
    expect(pushMock).not.toHaveBeenCalled()
  })
})
