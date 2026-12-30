export function isHangtagPrinted(record) {
  const flag = record?.hangtagPrinted
  return flag === true || flag === 1 || flag === '1'
}

export function hangtagPrintLabel(record) {
  return isHangtagPrinted(record) ? '已打印' : ''
}
