export const DETAIN_LIST_COLUMNS = [
  { key: 'id', label: 'ID' },
  { key: 'plateNo', label: '车牌号码' },
  { key: 'rescueTime', label: '施救时间' },
  { key: 'brandModel', label: '厂牌型号' },
  { key: 'entryNo', label: '入场编号' },
  { key: 'detainNo', label: '扣押编码' },
  { key: 'parkingLotName', label: '停放场地' },
  { key: 'yardArea', label: '停放区域' },
  { key: 'vehicleType', label: '车辆类型' },
  { key: 'vehicleColor', label: '车辆颜色' },
  { key: 'mileage', label: '行驶里程' },
  { key: 'importantEquipment', label: '车辆保护' },
  { key: 'hasKey', label: '有无钥匙' },
  { key: 'keyNo', label: '钥匙编号' },
  { key: 'detainDept', label: '扣押部门' },
  { key: 'rescuerName', label: '施救人员' },
  { key: 'rescueReason', label: '施救原因' },
  { key: 'rescueMethod', label: '施救方式' },
  { key: 'rescueAddress', label: '施救地点' },
  { key: 'stallNo', label: '车位编号' },
  { key: 'outTime', label: '出场时间' },
  { key: 'clearedAt', label: '清理时间' },
  { key: 'clerkName', label: '经办人' },
  { key: 'status', label: '状态' }
]

const ALL_KEYS = DETAIN_LIST_COLUMNS.map((column) => column.key)

export function columnStorageKey(username) {
  const name = String(username || '').trim()
  return `pc-detain-list-columns:${name || 'anon'}`
}

export function normalizeVisibleColumns(saved) {
  if (!Array.isArray(saved)) {
    return [...ALL_KEYS]
  }
  const selected = new Set(saved.filter((key) => ALL_KEYS.includes(key)))
  const next = ALL_KEYS.filter((key) => selected.has(key))
  return next.length ? next : [...ALL_KEYS]
}

export function readVisibleColumns(username, storage = globalThis.localStorage) {
  if (!storage) {
    return normalizeVisibleColumns(null)
  }
  try {
    const raw = storage.getItem(columnStorageKey(username))
    return normalizeVisibleColumns(raw ? JSON.parse(raw) : null)
  } catch {
    return normalizeVisibleColumns(null)
  }
}

export function writeVisibleColumns(username, keys, storage = globalThis.localStorage) {
  const next = normalizeVisibleColumns(keys)
  if (storage) {
    storage.setItem(columnStorageKey(username), JSON.stringify(next))
  }
  return next
}
