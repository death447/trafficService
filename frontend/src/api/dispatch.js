import request from '../utils/request'

export function listDispatches(params) {
  return request.get('/dispatch/list', { params })
}

export function getDispatch(id) {
  return request.get(`/dispatch/${id}`)
}

export function createDispatch(data) {
  return request.post('/dispatch', data)
}

export function updateDispatch(id, data) {
  return request.put(`/dispatch/${id}`, data)
}

export function updateDispatchLocation(id, data) {
  return request.put(`/dispatch/${id}/location`, data)
}

export function appendAccidentVehicle(orderId, data) {
  return request.post(`/dispatch/${orderId}/accident-vehicles`, data)
}

export function assignDispatch(id, data) {
  return request.post(`/dispatch/${id}/assign`, data)
}

export function completeDispatch(id) {
  return request.post(`/dispatch/${id}/complete`)
}

export function abortDispatch(id, data) {
  return request.post(`/dispatch/${id}/abort`, data)
}

export function getDispatchOverview() {
  return request.get('/dispatch/overview')
}

export function reassignAccidentVehicle(orderId, avId, assignmentId) {
  return request.post(`/dispatch/${orderId}/accident-vehicles/${avId}/reassign`, { assignmentId })
}

export function releaseAccidentVehicle(orderId, avId) {
  return request.post(`/dispatch/${orderId}/accident-vehicles/${avId}/release`)
}

export function markAccidentVehicleSelfLeft(orderId, avId, remark) {
  return request.post(`/dispatch/${orderId}/accident-vehicles/${avId}/self-left`, { remark })
}
