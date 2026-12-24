const test = require('node:test')
const assert = require('node:assert/strict')
const { canUseLiveCamera } = require('./liveCamera.js')

test('live camera needs a secure context and getUserMedia', () => {
  assert.equal(
    canUseLiveCamera({
      isSecureContext: true,
      getUserMedia: function getUserMedia() {}
    }),
    true
  )
  assert.equal(
    canUseLiveCamera({
      isSecureContext: false,
      getUserMedia: function getUserMedia() {}
    }),
    false
  )
  assert.equal(
    canUseLiveCamera({
      isSecureContext: true,
      getUserMedia: null
    }),
    false
  )
  assert.equal(canUseLiveCamera({}), false)
})
