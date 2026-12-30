import test from 'node:test'
import assert from 'node:assert/strict'
import { expandHangtagCopies, hangtagCopyCount } from './hangtagCopies.js'

test('vehicles with keys print two hangtags', () => {
  assert.equal(hangtagCopyCount({ hasKey: 'YES' }), 2)
  assert.equal(hangtagCopyCount({ hasKey: '有' }), 2)
})

test('vehicles without keys print one hangtag', () => {
  assert.equal(hangtagCopyCount({ hasKey: 'NO' }), 1)
  assert.equal(hangtagCopyCount({ hasKey: '无' }), 1)
})

test('blank or historical key values print one hangtag', () => {
  assert.equal(hangtagCopyCount({ hasKey: '' }), 1)
  assert.equal(hangtagCopyCount({ hasKey: '交警取走' }), 1)
  assert.equal(hangtagCopyCount({}), 1)
  assert.equal(hangtagCopyCount(null), 1)
})

test('print sheets repeat a keyed vehicle and keep one sheet otherwise', () => {
  const sheets = expandHangtagCopies([
    { id: 1, hasKey: 'YES' },
    { id: 2, hasKey: 'NO' }
  ])
  assert.deepEqual(sheets.map((item) => item.key), ['1-1', '1-2', '2-1'])
  assert.equal(sheets[0].row.id, 1)
  assert.equal(sheets[1].row.id, 1)
  assert.equal(sheets[2].row.id, 2)
})
