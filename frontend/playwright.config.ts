import { defineConfig, devices } from '@playwright/test'

/**
 * Playwright E2E テスト設定。
 *
 * 【前提条件】
 * - PostgreSQL および Spring Boot バックエンド（http://localhost:8080）が起動していること。
 * - フロントエンド開発サーバー（http://localhost:5173）は未起動なら自動起動し、
 *   既に起動済みの場合はそのまま再利用する。
 */
export default defineConfig({
  testDir: './e2e',
  fullyParallel: false,
  retries: 0,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: 'http://localhost:5173',
    trace: 'on-first-retry',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'] },
    },
  ],
  webServer: {
    command: 'npm run dev',
    url: 'http://localhost:5173',
    reuseExistingServer: true,
    timeout: 60_000,
  },
})
