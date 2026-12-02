import type { components } from './generated-api'

type ApiSchemas = components['schemas']

export type AttendanceType =
  | '通常勤務'
  | '有給休暇'
  | '午前半休'
  | '午後半休'
  | '休日出勤'
  | '欠勤'

export type WorkLocationType = '出社' | '在宅' | '外出'

// OpenAPI (api/openapi.yaml) から自動生成されたリクエスト／レスポンス型を再エクスポートする
export type RoleGroup = ApiSchemas['RoleGroupResponse']
export type RoleGroupSavePayload = ApiSchemas['RoleGroupSaveRequest']
export type User = ApiSchemas['UserResponse']
export type UserPageResponse = ApiSchemas['UserPageResponse']
export type UserCreatePayload = ApiSchemas['UserCreateRequest']
export type UserUpdatePayload = ApiSchemas['UserUpdateRequest']
export type LoginPayload = ApiSchemas['LoginRequest']

// attendanceType / workLocationType だけフロント側の厳密なユニオン型に絞り込む
export type AttendanceRecord = Omit<
  ApiSchemas['AttendanceResponse'],
  'attendanceType' | 'workLocationType'
> & {
  attendanceType: AttendanceType
  workLocationType: WorkLocationType | null
}

export type AttendanceCreatePayload = Omit<
  ApiSchemas['AttendanceCreateRequest'],
  'attendanceType' | 'workLocationType'
> & {
  attendanceType: AttendanceType
  workLocationType: WorkLocationType | null
}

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

export const ATTENDANCE_TYPES: AttendanceType[] = [
  '通常勤務',
  '有給休暇',
  '午前半休',
  '午後半休',
  '休日出勤',
  '欠勤',
]

export const WORK_LOCATION_TYPES: WorkLocationType[] = ['出社', '在宅', '外出']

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
