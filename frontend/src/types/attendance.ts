/**
 * フロントエンド全体で参照するドメイン型定義・定数・時刻計算ユーティリティ。
 *
 * 【generated-api.ts との使い分け】
 * - `generated-api.ts` は `api/openapi.yaml` から `npm run generate:api` で自動生成される（手編集禁止）。
 * - 本ファイルは手書きの窓口ファイルであり、各コンポーネントや API 層は原則として本ファイルから型を import する。
 */
import type { components } from './generated-api'

/** OpenAPI の components.schemas への短縮エイリアス */
type ApiSchemas = components['schemas']

// =============================================================================
// 区分値の厳密なユニオン型
// =============================================================================

/** 勤怠区分（プルダウン選択肢・バッジ色分け・休暇判定に使用） */
export type AttendanceType =
  | '通常勤務'
  | '有給休暇'
  | '午前半休'
  | '午後半休'
  | '休日出勤'
  | '欠勤'

/** 勤務場所区分（有給休暇・欠勤時は null になる） */
export type WorkLocationType = '出社' | '在宅' | '外出'

// =============================================================================
// API リクエスト／レスポンス型（OpenAPI 自動生成型の再エクスポート）
// =============================================================================

// そのままフロントで扱えるスキーマは、アプリ内で分かりやすい短い別名で再エクスポートする
export type RoleGroup = ApiSchemas['RoleGroupResponse']
export type RoleGroupSavePayload = ApiSchemas['RoleGroupSaveRequest']
export type User = ApiSchemas['UserResponse']
export type UserPageResponse = ApiSchemas['UserPageResponse']
export type UserCreatePayload = ApiSchemas['UserCreateRequest']
export type UserUpdatePayload = ApiSchemas['UserUpdateRequest']
export type LoginPayload = ApiSchemas['LoginRequest']

/**
 * 勤怠系スキーマは OpenAPI 上で attendanceType / workLocationType が汎用 string になっているため、
 * Omit で該当2項目だけ一旦除外し、フロント側の厳密なユニオン型で上書きする。
 * これにより、区分の打ち間違いを TypeScript のコンパイル時に検出できる。
 */
export type AttendanceRecord = Omit<
  ApiSchemas['AttendanceResponse'],
  'attendanceType' | 'workLocationType'
> & {
  attendanceType: AttendanceType
  workLocationType: WorkLocationType | null
}

/** 勤怠新規登録 API（POST /api/attendances）のリクエスト型 */
export type AttendanceCreatePayload = Omit<
  ApiSchemas['AttendanceCreateRequest'],
  'attendanceType' | 'workLocationType'
> & {
  attendanceType: AttendanceType
  workLocationType: WorkLocationType | null
}

/** 勤怠更新 API（PUT /api/attendances/{id}）のリクエスト型（楽観的ロック用の updatedAt を含む） */
export type AttendanceUpdatePayload = Omit<
  ApiSchemas['AttendanceUpdateRequest'],
  'attendanceType' | 'workLocationType'
> & {
  attendanceType: AttendanceType
  workLocationType: WorkLocationType | null
}

/** 勤怠入力フォーム用の状態型（新規登録時は id / updatedAt なし、更新時はあり） */
export type AttendanceFormState = AttendanceCreatePayload & {
  id?: number
  updatedAt?: string
}

// =============================================================================
// 画面選択肢用の定数配列
// =============================================================================

/** 勤怠区分セレクトボックスの選択肢一覧 */
export const ATTENDANCE_TYPES: AttendanceType[] = [
  '通常勤務',
  '有給休暇',
  '午前半休',
  '午後半休',
  '休日出勤',
  '欠勤',
]

/** 勤務場所ボタン（セグメントコントロール）の選択肢一覧 */
export const WORK_LOCATION_TYPES: WorkLocationType[] = ['出社', '在宅', '外出']

// =============================================================================
// 時刻フォーマット・実働時間計算ユーティリティ
// =============================================================================

/**
 * Spring Boot の LocalTime（"HH:mm:ss"）を HTML time input 用の "HH:mm" 形式に正規化する。
 */
export function normalizeTime(time: string | null | undefined): string {
  if (!time) return ''
  return time.slice(0, 5)
}

/**
 * 勤務日・開始時刻・終了日付・終了時刻・休憩時間から実働時間（分）を算出する。
 * 開始時刻または終了時刻が未入力の場合は null を返す。
 */
export function calcWorkingMinutes(record: {
  workDate: string
  startTime: string | null
  endDate: string | null
  endTime: string | null
  breakMinutes: number
  lateNightBreakMinutes: number
}): number | null {
  if (!record.workDate || !record.startTime || !record.endTime) return null

  const start = new Date(`${record.workDate}T${normalizeTime(record.startTime)}:00`)
  const endD = record.endDate || record.workDate
  const end = new Date(`${endD}T${normalizeTime(record.endTime)}:00`)

  if (Number.isNaN(start.getTime()) || Number.isNaN(end.getTime())) return null

  const diffMinutes = Math.round((end.getTime() - start.getTime()) / 60000)
  const totalBreak = (record.breakMinutes || 0) + (record.lateNightBreakMinutes || 0)
  return Math.max(0, diffMinutes - totalBreak)
}

/** 分数を「○h ○○m」形式の文字列に整形する（null の場合は「—」） */
export function formatMinutesAsHours(minutes: number | null): string {
  if (minutes === null) return '—'
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return `${h}h ${String(m).padStart(2, '0')}m`
}
