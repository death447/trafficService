import test from 'node:test'
import assert from 'node:assert/strict'
import { DICT_TABS, dictWritePayload, remarkLabel } from './dictPage.js'

test('dictionary page manages the five check-in option types', () => {
  assert.deepEqual(
    DICT_TABS.map((tab) => tab.type),
    ['DETAIN_DEPT', 'RESCUE_METHOD', 'VEHICLE_TYPE', 'VEHICLE_COLOR', 'VEHICLE_BRAND']
  )
})

test('brand remark is labeled as the letter group', () => {
  assert.equal(remarkLabel('VEHICLE_BRAND'), '字母')
  assert.equal(remarkLabel('DETAIN_DEPT'), '备注')
})

test('create and edit payload keeps the current tab type', () => {
  assert.deepEqual(
    dictWritePayload('VEHICLE_BRAND', {
      name: '测试厂牌',
      sortOrder: 3,
      status: 'ENABLED',
      remark: 'C'
    }),
    {
      dictType: 'VEHICLE_BRAND',
      name: '测试厂牌',
      sortOrder: 3,
      status: 'ENABLED',
      remark: 'C'
    }
  )
})
