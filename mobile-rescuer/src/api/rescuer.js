import { request, uploadFile } from '../utils/request'

const PREFIX = '/mobile/rescuer'

export function getProfile() {
  return request({ url: `${PREFIX}/profile` })
}

export function updateProfile(data) {
  return request({ url: `${PREFIX}/profile`, method: 'PUT', data })
}

export function bindVehicle(qrPayload) {
  return request({ url: `${PREFIX}/bind-vehicle`, method: 'POST', data: { qrPayload } })
}

export function getBoundVehicle({ showError = true } = {}) {
  return request({ url: `${PREFIX}/vehicle`, showError })
}

export function reportLocation(lng, lat, accuracy) {
  const data = { lng, lat }
  if (accuracy != null) data.accuracy = accuracy
  return request({ url: `${PREFIX}/location`, method: 'POST', data, showError: false })
}

export function listTasks(tab = 'todo') {
  return request({ url: `${PREFIX}/tasks`, data: { tab } })
}

export function getTask(id) {
  return request({ url: `${PREFIX}/tasks/${id}` })
}

export function acceptTask(id) {
  return request({ url: `${PREFIX}/tasks/${id}/accept`, method: 'POST' })
}

export function rejectTask(id, reason) {
  return request({ url: `${PREFIX}/tasks/${id}/reject`, method: 'POST', data: { reason } })
}

export function checkinTask(id, data, { showError = true } = {}) {
  return request({ url: `${PREFIX}/tasks/${id}/checkin`, method: 'POST', data, showError })
}

export function saveScene(id, data) {
  return request({ url: `${PREFIX}/tasks/${id}/scene`, method: 'POST', data })
}

export function savePark(id, data) {
  return request({ url: `${PREFIX}/tasks/${id}/park`, method: 'POST', data })
}

export function listMedia(id) {
  return request({ url: `${PREFIX}/tasks/${id}/media` })
}

export function uploadMedia(id, picked, bizType, accidentVehicleId) {
  const item = typeof picked === 'string' ? { path: picked } : (picked || {})
  const formData = { bizType }
  if (accidentVehicleId != null) formData.accidentVehicleId = accidentVehicleId
  return uploadFile({
    url: `${PREFIX}/tasks/${id}/media`,
    filePath: item.path,
    file: item.file,
    fileName: item.name,
    name: 'file',
    formData
  })
}

export function deleteMedia(id, mediaId) {
  return request({ url: `${PREFIX}/tasks/${id}/media/${mediaId}`, method: 'DELETE' })
}

export function completeTask(id) {
  return request({ url: `${PREFIX}/tasks/${id}/complete`, method: 'POST' })
}

export function appendAccidentVehicle(orderId, data) {
  return request({
    url: `${PREFIX}/tasks/${orderId}/accident-vehicles`,
    method: 'POST',
    data
  })
}

export function claimAccidentVehicle(orderId, avId) {
  return request({
    url: `${PREFIX}/tasks/${orderId}/accident-vehicles/${avId}/claim`,
    method: 'POST'
  })
}

export function releaseAccidentVehicle(orderId, avId) {
  return request({
    url: `${PREFIX}/tasks/${orderId}/accident-vehicles/${avId}/release`,
    method: 'POST'
  })
}

export function markAccidentVehicleDone(orderId, avId) {
  return request({
    url: `${PREFIX}/tasks/${orderId}/accident-vehicles/${avId}/done`,
    method: 'POST'
  })
}

export function markAccidentVehicleSelfLeft(orderId, avId, remark) {
  return request({
    url: `${PREFIX}/tasks/${orderId}/accident-vehicles/${avId}/self-left`,
    method: 'POST',
    data: { remark }
  })
}

export function listRescuerParkingLots() {
  return request({ url: `${PREFIX}/parking-lots` })
}

export function listRescuerParkingAreas(lotId) {
  return request({ url: `${PREFIX}/parking-lots/${lotId}/areas` })
}

export function detainInTask(id, data) {
  return request({ url: `${PREFIX}/tasks/${id}/detain-in`, method: 'POST', data })
}

export function getTaskDetain(id) {
  return request({ url: `${PREFIX}/tasks/${id}/detain` })
}

export function getTaskEntryNo(id) {
  return request({ url: `${PREFIX}/tasks/${id}/entry-no`, showError: false })
}

export function uploadDetainPhoto(detainId, picked) {
  const item = typeof picked === 'string' ? { path: picked } : (picked || {})
  return uploadFile({
    url: `${PREFIX}/detain/${detainId}/media`,
    filePath: item.path,
    file: item.file,
    fileName: item.name,
    name: 'file',
    formData: { bizType: 'PARK' }
  })
}

export function getDetainDetail(detainId) {
  return request({ url: `${PREFIX}/detain/${detainId}` })
}

export function listDetainMedia(detainId) {
  return request({ url: `${PREFIX}/detain/${detainId}/media` })
}

export function updateDetainInfo(detainId, data) {
  return request({ url: `${PREFIX}/detain/${detainId}`, method: 'PUT', data })
}

export function listDictOptions(type) {
  return request({ url: '/dict/enabled', data: { type }, showError: false })
}

export function listLegacyDetainOptions() {
  return request({ url: '/legacy/detain-options', showError: false })
}
