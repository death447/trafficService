const test = require('node:test')
const assert = require('node:assert/strict')
const { missingCheckinField } = require('./checkinRequired.js')

const complete = {
  detainNo: '177377372',
  vehicleType: '轿车',
  vehicleColor: '红色',
  detainDept: '一大队',
  rescueMethod: '清障',
  rescueAddress: '庆丰路',
  parkingLotId: '3',
  parkingAreaId: '8'
}

test('complete check-in has no missing required field', () => {
  assert.equal(missingCheckinField(complete), '')
})

test('reports the first missing required field', () => {
  assert.equal(missingCheckinField({ ...complete, detainNo: '  ' }), '请填写扣押编码')
  assert.equal(missingCheckinField({ ...complete, vehicleType: '' }), '请选择车辆类型')
  assert.equal(missingCheckinField({ ...complete, vehicleColor: '' }), '请选择车辆颜色')
  assert.equal(missingCheckinField({ ...complete, detainDept: '' }), '请选择扣押部门')
  assert.equal(missingCheckinField({ ...complete, rescueMethod: '' }), '请选择施救方式')
  assert.equal(missingCheckinField({ ...complete, rescueAddress: '' }), '请填写施救地点')
  assert.equal(missingCheckinField({ ...complete, parkingLotId: '' }), '请选择停放场地')
  assert.equal(missingCheckinField({ ...complete, parkingAreaId: '' }), '请选择停放区域')
})
