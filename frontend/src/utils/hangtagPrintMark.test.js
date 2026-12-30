import test from 'node:test'
import assert from 'node:assert/strict'
import { hangtagPrintLabel, isHangtagPrinted } from './hangtagPrintMark.js'

test('printed hangtags are recognized from the stored flag', () => {
  assert.equal(isHangtagPrinted({ hangtagPrinted: true }), true)
  assert.equal(isHangtagPrinted({ hangtagPrinted: 1 }), true)
  assert.equal(isHangtagPrinted({ hangtagPrinted: false }), false)
  assert.equal(isHangtagPrinted({ hangtagPrinted: 0 }), false)
  assert.equal(isHangtagPrinted({}), false)
  assert.equal(isHangtagPrinted(null), false)
})

test('printed hangtags show a clear printed label', () => {
  assert.equal(hangtagPrintLabel({ hangtagPrinted: true }), '已打印')
  assert.equal(hangtagPrintLabel({ hangtagPrinted: false }), '')
})
