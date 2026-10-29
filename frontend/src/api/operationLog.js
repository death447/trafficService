import request from '../utils/request'

export function listLogs(params) {
  return request.get('/operation-logs', { params })
}

export function getLog(id) {
  return request.get(`/operation-logs/${id}`)
}

export function getLogOptions() {
  return request.get('/operation-logs/options')
}
