import { describe, expect, it } from 'vitest'
import {
  calcWorkingMinutes,
  formatMinutesAsHours,
  normalizeTime,
} from '../attendance'

describe('normalizeTime', () => {
  it('HH:mm:ss 形式を HH:mm に正規化する', () => {
    expect(normalizeTime('09:00:00')).toBe('09:00')
    expect(normalizeTime('18:30')).toBe('18:30')
  })

  it('null や undefined は空文字を返す', () => {
    expect(normalizeTime(null)).toBe('')
    expect(normalizeTime(undefined)).toBe('')
  })
})

describe('calcWorkingMinutes', () => {
  it('通常勤務（9:00〜18:00 / 休憩60分）の実働時間を 480 分として計算する', () => {
    const mins = calcWorkingMinutes({
      workDate: '2026-12-01',
      startTime: '09:00:00',
      endDate: '2026-12-01',
      endTime: '18:00:00',
      breakMinutes: 60,
      lateNightBreakMinutes: 0,
    })
    expect(mins).toBe(480)
  })

  it('翌日退勤（22:00〜翌日 05:00 / 通常休憩30分 + 深夜休憩30分）を 360 分として計算する', () => {
    const mins = calcWorkingMinutes({
      workDate: '2026-12-01',
      startTime: '22:00',
      endDate: '2026-12-02',
      endTime: '05:00',
      breakMinutes: 30,
      lateNightBreakMinutes: 30,
    })
    expect(mins).toBe(360)
  })

  it('休憩が勤務時間を超える場合は 0 分を下限とする', () => {
    const mins = calcWorkingMinutes({
      workDate: '2026-12-01',
      startTime: '09:00',
      endDate: '2026-12-01',
      endTime: '09:30',
      breakMinutes: 60,
      lateNightBreakMinutes: 0,
    })
    expect(mins).toBe(0)
  })

  it('開始時刻または終了時刻が未入力の場合は null を返す', () => {
    expect(
      calcWorkingMinutes({
        workDate: '2026-12-01',
        startTime: null,
        endDate: '2026-12-01',
        endTime: '18:00',
        breakMinutes: 0,
        lateNightBreakMinutes: 0,
      })
    ).toBeNull()
  })
})

describe('formatMinutesAsHours', () => {
  it('分数を ○h ○○m 形式に整形する', () => {
    expect(formatMinutesAsHours(480)).toBe('8h 00m')
    expect(formatMinutesAsHours(65)).toBe('1h 05m')
    expect(formatMinutesAsHours(null)).toBe('—')
  })
})
