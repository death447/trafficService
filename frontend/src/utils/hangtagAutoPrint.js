export const HANGTAG_POLL_MS = 60 * 1000
export const HANGTAG_AUTO_PRINT_KEY = 'hangtag-auto-print'

export function readAutoPrintEnabled(storage = globalThis.localStorage) {
  try {
    return storage?.getItem(HANGTAG_AUTO_PRINT_KEY) === '1'
  } catch {
    return false
  }
}

export function writeAutoPrintEnabled(enabled, storage = globalThis.localStorage) {
  try {
    storage?.setItem(HANGTAG_AUTO_PRINT_KEY, enabled ? '1' : '0')
  } catch {
    // ignore storage failures
  }
}

export function remainingPollSeconds(nextPollAt, now = Date.now()) {
  if (!nextPollAt) return 0
  return Math.max(0, Math.ceil((nextPollAt - now) / 1000))
}

export function formatPollCountdown(seconds) {
  if (!seconds) return '正在检查未打印吊牌'
  return `距下次自动打印检查还有 ${seconds} 秒`
}

export function shouldAutoFinishPrint(printQueueLength) {
  return Number(printQueueLength) > 0
}

export function autoPrintFinishHint(markOk, count) {
  if (markOk) return `已自动打印 ${count} 张吊牌`
  return '标记已打印失败，这些吊牌仍为未打印'
}
