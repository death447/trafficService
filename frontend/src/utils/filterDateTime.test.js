import { describe, it } from 'node:test'
import assert from 'node:assert/strict'
import {
  formatFilterDateTime,
  monthCells,
  parseFilterDateTime,
  shiftMonth,
  toFilterDateTime
} from './filterDateTime.js'

describe('filterDateTime', () => {
  it('keeps datetime-local values and shows a readable Chinese time', () => {
    assert.deepEqual(parseFilterDateTime('2026-12-29T17:17'), {
      date: '2026-12-29',
      hour: '17',
      minute: '17'
    })
    assert.equal(formatFilterDateTime('2026-12-29T17:17'), '2026-12-29 17:17')
    assert.equal(toFilterDateTime('2026-12-29', 8, 5), '2026-12-29T08:05')
  })

  it('builds a Monday-first month grid', () => {
    const cells = monthCells(2026, 11)
    assert.equal(cells.length, 42)
    assert.equal(cells[0].date, '2026-11-30')
    assert.equal(cells.find((cell) => cell.date === '2026-12-01')?.inMonth, true)
    assert.deepEqual(shiftMonth(2026, 11, 1), { year: 2027, monthIndex: 0 })
  })
})
