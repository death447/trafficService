import test from 'node:test'
import assert from 'node:assert/strict'
import {
  DETAIN_LIST_COLUMNS,
  columnStorageKey,
  normalizeVisibleColumns
} from './detainListColumns.js'

const allKeys = DETAIN_LIST_COLUMNS.map((column) => column.key)

test('missing cache shows every list column', () => {
  assert.deepEqual(normalizeVisibleColumns(null), allKeys)
})

test('saved visible columns are restored and unknown keys are dropped', () => {
  assert.deepEqual(
    normalizeVisibleColumns(['id', 'plateNo', 'not-a-column', 'status']),
    ['id', 'plateNo', 'status']
  )
})

test('empty or invalid cache falls back to every column', () => {
  assert.deepEqual(normalizeVisibleColumns([]), allKeys)
  assert.deepEqual(normalizeVisibleColumns(['gone']), allKeys)
  assert.deepEqual(normalizeVisibleColumns('plateNo'), allKeys)
})

test('rescue time is listed immediately after plate number', () => {
  const keys = DETAIN_LIST_COLUMNS.map((column) => column.key)
  assert.equal(keys[keys.indexOf('plateNo') + 1], 'rescueTime')
})

test('column cache is stored per username', () => {
  assert.equal(columnStorageKey('admin'), 'pc-detain-list-columns:admin')
  assert.equal(columnStorageKey(''), 'pc-detain-list-columns:anon')
})
