import { expect, test } from '@playwright/test'

/**
 * 勤怠アプリの重要導線を実ブラウザで一気通貫検証する E2E テスト。
 *
 * 検証シナリオ:
 * 1. 未ログイン時の /login リダイレクトとログイン失敗時のエラー表示
 * 2. ログイン → 勤怠登録 → ブラウザリロード(F5) → DB永続化の再取得確認 → 削除クリーンアップ
 */
test.describe('勤怠アプリ E2E 重要導線', () => {
  test('未ログイン時は /login にリダイレクトされ、誤った認証情報ではエラーが表示される', async ({
    page,
  }) => {
    await page.goto('/')
    await expect(page).toHaveURL(/\/login$/)

    await page.locator('input[autocomplete="username"]').fill('admin')
    await page.locator('input[autocomplete="current-password"]').fill('wrong-password')
    await page.locator('button.login-submit').click()

    await expect(page.locator('.login-error')).toBeVisible()
    await expect(page.locator('.login-error')).toContainText('正しくありません')
  })

  test('ログイン → 勤怠登録 → リロード(F5)でDB永続化を確認 → 削除してクリーンアップできる', async ({
    page,
  }) => {
    // テスト対象日（既存データと衝突しにくい月末固定日を使用）
    const targetDate = '2026-12-28'
    const markerRemark = `E2E検証_${Date.now()}`

    // 1. ログイン
    await page.goto('/login')
    await page.locator('input[autocomplete="username"]').fill('admin')
    await page.locator('input[autocomplete="current-password"]').fill('pass1234')
    await page.locator('button.login-submit').click()
    await expect(page).toHaveURL(/\/$/)

    // 2. 対象日を選択し、もし前回残骸があれば先に削除しておく
    const workDateInput = page.locator('#workDate')
    await expect(workDateInput).toBeVisible()
    await workDateInput.fill(targetDate)

    const deleteBtn = page.getByRole('button', { name: '削除' })
    if (await deleteBtn.isVisible()) {
      await deleteBtn.click()
      await expect(page.locator('.saved-chip')).toBeHidden()
    }

    // 3. 「定時 (在宅)」プリセットを適用し、一意な備考を入力して登録
    await page.getByRole('button', { name: /定時 \(在宅\)/ }).click()
    await page.locator('#remarks').fill(markerRemark)
    await page.getByRole('button', { name: '登録する' }).click()

    await expect(page.locator('.saved-chip')).toBeVisible()
    await expect(page.locator('.saved-chip')).toHaveText('登録済')

    // 4. ブラウザをリロード（F5）し、セッション維持と DB からの再取得を確認
    await page.reload()
    await expect(page).toHaveURL(/\/$/)
    await expect(workDateInput).toBeVisible()
    await workDateInput.fill(targetDate)

    await expect(page.locator('.saved-chip')).toBeVisible()
    await expect(page.locator('#startTime')).toHaveValue('09:00')
    await expect(page.locator('#endTime')).toHaveValue('18:00')
    await expect(page.locator('#remarks')).toHaveValue(markerRemark)

    // 5. テストデータを削除してクリーンアップし、リロード後も消えていることを確認
    await page.getByRole('button', { name: '削除' }).click()
    await expect(page.locator('.saved-chip')).toBeHidden()

    await page.reload()
    await expect(workDateInput).toBeVisible()
    await workDateInput.fill(targetDate)
    await expect(page.locator('.saved-chip')).toBeHidden()
    await expect(page.locator('#remarks')).toHaveValue('')
  })
})
