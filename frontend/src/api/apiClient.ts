/**
 * フロントエンド共通 API 通信基盤。
 *
 * axios 等の外部 HTTP ライブラリは導入せず、ブラウザ標準の `fetch` を共通ラッパー `requestApi` で
 * 包むことで、セッション Cookie 送信・バックエンド未接続検知・401 検知を一元管理している。
 * 機能別の API モジュール（attendanceApi.ts 等）はこの基盤を利用して通信を行う。
 */
import { ERROR_MESSAGES } from '../constants/errorMessages'

/**
 * 楽観的ロック競合（HTTP 409 Conflict）を表す専用エラークラス。
 */
export class OptimisticLockError extends Error {
  constructor(message: string) {
    super(message)
    this.name = 'OptimisticLockError'
  }
}

/** 401 未認証レスポンス受信時に呼び出されるコールバック（ルーター側で登録） */
let onUnauthorized: (() => void) | null = null

/**
 * 認証 API 以外で 401 を受け取った際のログアウト誘導ハンドラを登録する。
 */
export function setUnauthorizedHandler(handler: () => void): void {
  onUnauthorized = handler
}

/**
 * Vite プロキシ経由でバックエンド未起動時などに返る 502+ または非 JSON 500 レスポンスを判定する。
 */
function isBackendUnreachableResponse(res: Response): boolean {
  if (res.status >= 502) return true
  if (res.status === 500) {
    const contentType = res.headers.get('content-type') || ''
    return !contentType.includes('application/json')
  }
  return false
}

/** レスポンス JSON の message フィールドを取り出し、取得できない場合はフォールバック文言を返す */
export async function parseErrorMessage(res: Response, fallback: string): Promise<string> {
  const errBody = (await res.json().catch(() => null)) as { message?: string } | null
  return errBody?.message || `${fallback} (HTTP ${res.status})`
}

/**
 * セッション Cookie 付き（{@code credentials: 'include'}）かつ CSRF 対策カスタムヘッダ付きで API を呼び出す共通ラッパー。
 * サーバー到達不可や 401 セッション切れを共通ハンドリングする。
 */
export async function requestApi(url: string, init?: RequestInit): Promise<Response> {
  const headers = new Headers(init?.headers)
  if (!headers.has('X-Requested-With')) {
    headers.set('X-Requested-With', 'XMLHttpRequest')
  }

  let res: Response
  try {
    res = await fetch(url, {
      credentials: 'include',
      ...init,
      headers,
    })
  } catch {
    throw new Error(ERROR_MESSAGES.BACKEND_UNREACHABLE)
  }

  if (isBackendUnreachableResponse(res)) {
    throw new Error(ERROR_MESSAGES.BACKEND_UNREACHABLE)
  }

  // 認証系API以外で 401 が返った場合はセッション切れとみなしログイン画面へ戻す
  if (res.status === 401 && !url.startsWith('/api/auth/')) {
    onUnauthorized?.()
  }

  return res
}
