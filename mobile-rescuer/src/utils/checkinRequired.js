'use strict'

function text(value) {
  return String(value == null ? '' : value).trim()
}

function missingCheckinField(form) {
  const data = form || {}
  if (!text(data.detainNo)) return '请填写扣押编码'
  if (!text(data.vehicleType)) return '请选择车辆类型'
  if (!text(data.vehicleColor)) return '请选择车辆颜色'
  if (!text(data.detainDept)) return '请选择扣押部门'
  if (!text(data.rescueMethod)) return '请选择施救方式'
  if (!text(data.rescueAddress)) return '请填写施救地点'
  if (!text(data.parkingLotId)) return '请选择停放场地'
  if (!text(data.parkingAreaId)) return '请选择停放区域'
  return ''
}

module.exports = {
  missingCheckinField
}
