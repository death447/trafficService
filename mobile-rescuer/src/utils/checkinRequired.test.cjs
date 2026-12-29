const test = require('node:test')
const assert = require('node:assert/strict')
const { missingCheckinField } = require('./checkinRequired.js')

const complete = {
  detainNo: '177377372',
  plateNo: '浙F12345',
  vehicleType: '轿车',
  vehicleColor: '',
  importantEquipment: '是',
  hasKey: 'YES',
  detainDept: '一大队',
  rescueMethod: '清障',
  rescueAddress: '庆丰路',
  parkingLotId: '3',
  parkingAreaId: '8'
}

test('complete check-in has no missing required field', () => {
  assert.equal(missingCheckinField(complete), '')
})

test('color is optional and does not block check-in', () => {
  assert.equal(missingCheckinField({ ...complete, vehicleColor: '' }), '')
})

test('reports the first missing required field', () => {
  assert.equal(missingCheckinField({ ...complete, detainNo: '  ' }), '请填写扣押编码')
  assert.equal(missingCheckinField({ ...complete, plateNo: '' }), '请填写车牌号码')
  assert.equal(missingCheckinField({ ...complete, vehicleType: '' }), '请选择车辆类型')
  assert.equal(missingCheckinField({ ...complete, importantEquipment: '' }), '请选择车辆保护')
  assert.equal(missingCheckinField({ ...complete, importantEquipment: '无' }), '请选择车辆保护')
  assert.equal(missingCheckinField({ ...complete, hasKey: '' }), '请选择有无钥匙')
  assert.equal(missingCheckinField({ ...complete, detainDept: '' }), '请选择扣押部门')
  assert.equal(missingCheckinField({ ...complete, rescueMethod: '' }), '请选择施救方式')
  assert.equal(missingCheckinField({ ...complete, rescueAddress: '' }), '请填写施救地点')
  assert.equal(missingCheckinField({ ...complete, parkingLotId: '' }), '请选择停放场地')
  assert.equal(missingCheckinField({ ...complete, parkingAreaId: '' }), '请选择停放区域')
})
