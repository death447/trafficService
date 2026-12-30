import test from 'node:test'
import assert from 'node:assert/strict'
import {
  HANGTAG_AUTO_PRINT_KEY,
  HANGTAG_POLL_MS,
  autoPrintFinishHint,
  formatPollCountdown,
  readAutoPrintEnabled,
  remainingPollSeconds,
  shouldAutoFinishPrint,
  writeAutoPrintEnabled
} from './hangtagAutoPrint.js'

test('hangtag poll interval is one minute', () => {
  assert.equal(HANGTAG_POLL_MS, 60000)
})

test('auto print stays off until the station turns it on', () => {
  const store = new Map()
  const storage = {
    getItem: (key) => (store.has(key) ? store.get(key) : null),
    setItem: (key, value) => store.set(key, String(value))
  }
  assert.equal(readAutoPrintEnabled(storage), false)
  writeAutoPrintEnabled(true, storage)
  assert.equal(store.get(HANGTAG_AUTO_PRINT_KEY), '1')
  assert.equal(readAutoPrintEnabled(storage), true)
})

test('countdown shows whole seconds until the next poll', () => {
  assert.equal(remainingPollSeconds(16000, 1000), 15)
  assert.equal(remainingPollSeconds(1001, 1000), 1)
  assert.equal(remainingPollSeconds(1000, 1000), 0)
  assert.equal(remainingPollSeconds(500, 1000), 0)
})

test('countdown text names the next auto print check', () => {
  assert.equal(formatPollCountdown(45), '距下次自动打印检查还有 45 秒')
  assert.equal(formatPollCountdown(0), '正在检查未打印吊牌')
})

test('auto print finishes without a confirm step', () => {
  assert.equal(shouldAutoFinishPrint(2), true)
  assert.equal(shouldAutoFinishPrint(0), false)
})

test('successful auto print is marked finished', () => {
  assert.equal(autoPrintFinishHint(true, 3), '已自动打印 3 张吊牌')
})

test('failed mark keeps hangtags unprinted', () => {
  assert.equal(autoPrintFinishHint(false, 3), '标记已打印失败，这些吊牌仍为未打印')
})
