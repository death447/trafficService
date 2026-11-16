import { request } from '../utils/request'

export function getClientConfig() {
  return request({ url: '/auth/dingtalk/client-config' })
}

export function dingtalkLogin(authCode) {
  return request({
    url: '/auth/dingtalk/login',
    method: 'POST',
    data: { authCode },
    showError: false
  })
}

export function dingtalkBind({ authCode, username, password }) {
  return request({
    url: '/auth/dingtalk/bind',
    method: 'POST',
    data: { authCode, username, password },
    showError: false
  })
}

export function dingtalkUnbind() {
  return request({
    url: '/auth/dingtalk/unbind',
    method: 'POST'
  })
}

export function fetchJsapiConfig(url) {
  return request({
    url: '/auth/dingtalk/jsapi-config',
    data: { url }
  })
}
