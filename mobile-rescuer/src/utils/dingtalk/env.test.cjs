const test = require('node:test')
const assert = require('node:assert/strict')
const { detectDingTalk, isDingTalk } = require('./env.js')

test('detect DingTalk UA', () => {
  assert.equal(detectDingTalk('Mozilla/5.0 DingTalk(6.5.35)'), true)
  assert.equal(detectDingTalk('Mozilla/5.0 Chrome'), false)
})

test('isDingTalk uses navigator.userAgent when available', () => {
  const prev = globalThis.navigator
  Object.defineProperty(globalThis, 'navigator', {
    value: { userAgent: 'Mozilla/5.0 DingTalk(6.5.35)' },
    configurable: true,
    writable: true
  })
  try {
    assert.equal(isDingTalk(), true)
  } finally {
    if (prev === undefined) {
      delete globalThis.navigator
    } else {
      Object.defineProperty(globalThis, 'navigator', {
        value: prev,
        configurable: true,
        writable: true
      })
    }
  }
})
