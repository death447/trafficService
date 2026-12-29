const WEEKDAYS = ['一', '二', '三', '四', '五', '六', '日']

export function pad2(value) {
  return String(value).padStart(2, '0')
}

export function weekdayLabels() {
  return WEEKDAYS.slice()
}

export function parseFilterDateTime(value) {
  const text = String(value || '').trim()
  const match = text.match(/^(\d{4})-(\d{2})-(\d{2})(?:[T ](\d{2}):(\d{2}))?/)
  if (!match) return null
  return {
    date: `${match[1]}-${match[2]}-${match[3]}`,
    hour: match[4] || '00',
    minute: match[5] || '00'
  }
}

export function formatFilterDateTime(value) {
  const parsed = parseFilterDateTime(value)
  if (!parsed) return ''
  return `${parsed.date} ${parsed.hour}:${parsed.minute}`
}

export function toFilterDateTime(date, hour, minute) {
  if (!date) return ''
  return `${date}T${pad2(hour)}:${pad2(minute)}`
}

export function monthTitle(year, monthIndex) {
  return `${year}年${monthIndex + 1}月`
}

export function shiftMonth(year, monthIndex, delta) {
  const next = new Date(year, monthIndex + delta, 1)
  return { year: next.getFullYear(), monthIndex: next.getMonth() }
}

export function monthCells(year, monthIndex) {
  const first = new Date(year, monthIndex, 1)
  const mondayOffset = (first.getDay() + 6) % 7
  const start = new Date(year, monthIndex, 1 - mondayOffset)
  const cells = []
  for (let i = 0; i < 42; i += 1) {
    const day = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i)
    cells.push({
      date: `${day.getFullYear()}-${pad2(day.getMonth() + 1)}-${pad2(day.getDate())}`,
      day: day.getDate(),
      inMonth: day.getMonth() === monthIndex
    })
  }
  return cells
}

export function todayDate(now = new Date()) {
  return `${now.getFullYear()}-${pad2(now.getMonth() + 1)}-${pad2(now.getDate())}`
}
