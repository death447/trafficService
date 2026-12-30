import { request, uploadFile } from '../utils/request'

export function listDetains(params) {
  return request({ url: '/detain/list', data: params })
}

export function detainStats(status) {
  return request({ url: '/detain/stats', data: status ? { status } : {} })
}

export function detainYards() {
  return request({ url: '/detain/yards' })
}

export function listUnassignedDetains(params) {
  return request({ url: '/detain/yards/unassigned', data: params })
}

export function getDetain(id) {
  return request({ url: `/detain/${id}` })
}

export function allocateEntryNo() {
  return request({ url: '/detain/entry-no' })
}

export function checkInDetain(data) {
  return request({ url: '/detain', method: 'POST', data })
}

export function updateDetain(id, data) {
  return request({ url: `/detain/${id}`, method: 'PUT', data })
}

export function checkOutDetain(id, data) {
  return request({ url: `/detain/${id}/out`, method: 'POST', data: data || {} })
}

export function clearDetain(id, data) {
  return request({ url: `/detain/${id}/clear`, method: 'POST', data: data || {} })
}

export function deleteDetain(id) {
  return request({ url: `/detain/${id}`, method: 'DELETE' })
}

export function listDetainMedia(id) {
  return request({ url: `/detain/${id}/media` })
}

export function uploadDetainMedia(id, picked, bizType) {
  const item = typeof picked === 'string' ? { path: picked } : (picked || {})
  return uploadFile({
    url: `/detain/${id}/media`,
    filePath: item.path,
    file: item.file,
    fileName: item.name,
    name: 'file',
    formData: { bizType }
  })
}
