import request from '../utils/request'

export function listDetains(params) {
  return request.get('/detain/list', { params })
}

export function listHangtags(params) {
  return request.get('/detain/hangtags', { params })
}

export function getHangtag(id) {
  return request.get(`/detain/hangtags/${id}`)
}

export function listUnprintedHangtags() {
  return request.get('/detain/hangtags/unprinted')
}

export function markHangtagsPrinted(ids) {
  return request.post('/detain/hangtags/printed', { ids })
}

export function exportDetains(params) {
  return request.get('/detain/export', { params, responseType: 'blob', timeout: 120000 })
}

export function getDetain(id) {
  return request.get(`/detain/${id}`)
}

export function allocateEntryNo() {
  return request.get('/detain/entry-no')
}

export function checkInDetain(data) {
  return request.post('/detain', data)
}

export function updateDetain(id, data) {
  return request.put(`/detain/${id}`, data)
}

export function checkOutDetain(id, data) {
  return request.post(`/detain/${id}/out`, data || {})
}

export function clearDetain(id, data) {
  return request.post(`/detain/${id}/clear`, data || {})
}

export function deleteDetain(id) {
  return request.delete(`/detain/${id}`)
}

export function listDetainMedia(id) {
  return request.get(`/detain/${id}/media`)
}

export function uploadDetainMedia(id, file, bizType) {
  const data = new FormData()
  data.append('file', file)
  data.append('bizType', bizType)
  return request.post(`/detain/${id}/media`, data)
}
