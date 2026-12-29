export const DICT_TABS = [
  { type: 'DETAIN_DEPT', label: '扣押部门' },
  { type: 'RESCUE_METHOD', label: '施救方式' },
  { type: 'VEHICLE_TYPE', label: '车辆类型' },
  { type: 'VEHICLE_COLOR', label: '车辆颜色' },
  { type: 'VEHICLE_BRAND', label: '厂牌' }
]

export function remarkLabel(dictType) {
  return dictType === 'VEHICLE_BRAND' ? '字母' : '备注'
}

export function dictWritePayload(dictType, form) {
  return {
    dictType,
    name: form.name,
    sortOrder: form.sortOrder ?? 0,
    status: form.status,
    remark: form.remark || null
  }
}
