'use strict'

function text(value) {
  return String(value == null ? '' : value).trim()
}

function missingCheckinField(form) {
  const data = form || {}
  if (!text(data.detainNo)) return '请填写扣押编码'
  if (!text(data.plateNo)) return '请填写车牌号码'
  if (!text(data.vehicleType)) return '请选择车辆类型'
  const protection = text(data.importantEquipment)
  if (protection !== '是' && protection !== '否') return '请选择车辆保护'
  const hasKey = text(data.hasKey)
  if (hasKey !== 'YES' && hasKey !== 'NO' && hasKey !== '有' && hasKey !== '无') return '请选择有无钥匙'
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
