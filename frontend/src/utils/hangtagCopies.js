export function hangtagCopyCount(record) {
  const value = String(record?.hasKey || '').trim()
  return value === 'YES' || value === '有' ? 2 : 1
}

export function expandHangtagCopies(rows) {
  const sheets = []
  for (const row of rows || []) {
    const copies = hangtagCopyCount(row)
    for (let copy = 1; copy <= copies; copy += 1) {
      sheets.push({
        row,
        copy,
        key: `${row?.id ?? 'row'}-${copy}`
      })
    }
  }
  return sheets
}
