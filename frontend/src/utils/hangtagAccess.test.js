import test from 'node:test'
import assert from 'node:assert/strict'
import {
  isHangtagOnlyAccount,
  landingPathForPermissions
} from './hangtagAccess.js'

test('hangtag-only account lands on the hangtag board', () => {
  assert.equal(isHangtagOnlyAccount(['hangtag:manage']), true)
  assert.equal(landingPathForPermissions(['hangtag:manage']), '/detained-vehicles/hangtags')
})

test('accounts with other modules keep the overview landing', () => {
  assert.equal(isHangtagOnlyAccount(['hangtag:manage', 'detain:print']), false)
  assert.equal(landingPathForPermissions(['detain:manage', 'detain:query']), '/')
})
