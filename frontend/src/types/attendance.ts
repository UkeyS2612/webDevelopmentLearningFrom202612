export type AttendanceType =
  | '通常勤務'
  | '有給休暇'
  | '午前半休'
  | '午後半休'
  | '休日出勤'
  | '欠勤'

export type WorkLocationType = '出社' | '在宅' | '外出'

export interface RoleGroup {
  id: number
  code: string
  name: string
  canViewAll: boolean
  createdAt?: string
}

export interface RoleGroupSavePayload {
  code: string
  name: string
  canViewAll: boolean
}

export interface User {
  id: number
  name: string
  nameKana: string
  loginId: string
  roleGroupId: number
  roleGroupCode: string
  roleGroupName: string
  canViewAll: boolean
  createdAt?: string
}

export interface UserPageResponse {
  items: User[]
  total: number
  page: number
  size: number
  totalPages: number
}

export interface UserSavePayload {
  name?: string
  nameKana?: string
  loginId?: string
  password?: string
  roleGroupId?: number
}

export interface LoginPayload {
  loginId: string
  password: string
}

export interface AttendanceRecord {
  id?: number
  userId: number
  workDate: string // YYYY-MM-DD
  startTime: string | null // HH:mm or HH:mm:ss
  endTime: string | null // HH:mm or HH:mm:ss
  endDate: string | null // YYYY-MM-DD
  breakMinutes: number
  lateNightBreakMinutes: number
  attendanceType: AttendanceType
  workLocationType: WorkLocationType
  remarks: string
  createdAt?: string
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
 * Normalizes "HH:mm:ss" from Spring Boot LocalTime to "HH:mm" for HTML time inputs.
 */
export function normalizeTime(time: string | null | undefined): string {
  if (!time) return ''
  return time.slice(0, 5)
}

/**
 * Calculates actual working minutes from workDate, startTime, endDate, endTime, and breaks.
 * Returns null if startTime or endTime is missing.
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

export function formatMinutesAsHours(minutes: number | null): string {
  if (minutes === null) return '—'
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return `${h}h ${String(m).padStart(2, '0')}m`
}
