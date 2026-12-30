import { httpErrorMessage } from './httpError.js'
import { buildMediaUrl } from './mediaUrl.js'
import { prepareUploadFile, prepareUploadPath } from './heicImage.js'
import { attachmentLabel } from './mediaKind.js'

const API_BASE = import.meta.env.VITE_API_BASE || 'http://localhost:8080/api'

export function getApiBase() {
  return API_BASE.replace(/\/$/, '')
}

/** Origin for static uploads: strip trailing /api */
export function getUploadOrigin() {
  return getApiBase().replace(/\/api\/?$/, '')
}

export function mediaUrl(filePath) {
  const pageOrigin =
    typeof window !== 'undefined' && window.location ? window.location.origin : ''
  return buildMediaUrl(filePath, { apiBase: getApiBase(), pageOrigin })
}

function clearAuthAndGoLogin() {
  uni.removeStorageSync('token')
  uni.removeStorageSync('userId')
  uni.removeStorageSync('username')
  uni.removeStorageSync('permissions')
  uni.removeStorageSync('roles')
  uni.removeStorageSync('workspace')
  uni.reLaunch({ url: '/pages/login/index' })
}

/**
 * uni.request wrapper
 * @param {{ url: string, method?: string, data?: any, header?: object, showError?: boolean }} options
 */
export function request(options = {}) {
  const { url, method = 'GET', data, header = {}, showError = true } = options
  const token = uni.getStorageSync('token')
  const fullUrl = url.startsWith('http') ? url : `${getApiBase()}${url.startsWith('/') ? '' : '/'}${url}`

  return new Promise((resolve, reject) => {
    uni.request({
      url: fullUrl,
      method,
      data,
      header: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...header
      },
      success: (res) => {
        if (res.statusCode === 401) {
          clearAuthAndGoLogin()
          reject(new Error('未登录或登录已过期'))
          return
        }
        const body = res.data
        if (res.statusCode >= 200 && res.statusCode < 300) {
          if (body && typeof body === 'object' && 'code' in body) {
            if (body.code === 200) {
              resolve(body)
              return
            }
            if (body.code === 401) {
              clearAuthAndGoLogin()
              reject(new Error(body.message || '未登录或登录已过期'))
              return
            }
            if (showError) {
              uni.showToast({ title: body.message || '请求失败', icon: 'none' })
            }
            const err = new Error(body.message || '请求失败')
            err.code = body.code
            reject(err)
            return
          }
          resolve(body)
          return
        }
        const msg = httpErrorMessage(res.statusCode, body)
        if (showError) {
          uni.showToast({ title: msg, icon: 'none' })
        }
        reject(new Error(msg))
      },
      fail: (err) => {
        if (showError) {
          uni.showToast({ title: '网络异常', icon: 'none' })
        }
        reject(err)
      }
    })
  })
}

export function downloadAttachment(urlOrPath, name) {
  const href = /^https?:\/\//i.test(urlOrPath) || String(urlOrPath || '').startsWith('blob:')
    ? urlOrPath
    : mediaUrl(urlOrPath)
  const label = name || attachmentLabel(urlOrPath)
  if (typeof document === 'undefined') {
    uni.showToast({ title: '请在浏览器中下载', icon: 'none' })
    return
  }
  const link = document.createElement('a')
  link.href = href
  link.download = label
  link.target = '_blank'
  link.rel = 'noopener'
  document.body.appendChild(link)
  link.click()
  link.remove()
}

function parseUploadBody(res, resolve, reject) {
  if (res.statusCode === 401) {
    clearAuthAndGoLogin()
    reject(new Error('未登录或登录已过期'))
    return
  }
  let body = res.data
  try {
    body = typeof body === 'string' ? JSON.parse(body) : body
  } catch (_) {
    /* keep raw */
  }
  if (body && body.code === 200) {
    resolve(body)
    return
  }
  const msg = (body && body.message) || '上传失败'
  uni.showToast({ title: msg, icon: 'none' })
  reject(new Error(msg))
}

export async function uploadFile({ url, filePath, name = 'file', formData = {}, file, fileName }) {
  const token = uni.getStorageSync('token')
  const fullUrl = url.startsWith('http') ? url : `${getApiBase()}${url.startsWith('/') ? '' : '/'}${url}`

  if (file && typeof FormData !== 'undefined' && typeof fetch === 'function') {
    let prepared = file
    try {
      prepared = await prepareUploadFile(file)
    } catch (_) {
      uni.showToast({ title: 'HEIC 照片转换失败', icon: 'none' })
      throw new Error('HEIC 照片转换失败')
    }
    const body = new FormData()
    Object.keys(formData || {}).forEach((key) => {
      if (formData[key] != null) body.append(key, formData[key])
    })
    body.append(name, prepared, fileName || prepared.name || fileNameFromBlob(prepared))
    const response = await fetch(fullUrl, {
      method: 'POST',
      headers: token ? { Authorization: `Bearer ${token}` } : {},
      body
    })
    const text = await response.text()
    return new Promise((resolve, reject) => {
      parseUploadBody({ statusCode: response.status, data: text }, resolve, reject)
    })
  }

  let uploadPath = filePath
  try {
    uploadPath = await prepareUploadPath(filePath)
  } catch (_) {
    uni.showToast({ title: 'HEIC 照片转换失败', icon: 'none' })
    throw new Error('HEIC 照片转换失败')
  }

  return new Promise((resolve, reject) => {
    uni.uploadFile({
      url: fullUrl,
      filePath: uploadPath,
      name,
      formData,
      header: {
        ...(token ? { Authorization: `Bearer ${token}` } : {})
      },
      success: (res) => parseUploadBody(res, resolve, reject),
      fail: (err) => {
        uni.showToast({ title: '上传失败', icon: 'none' })
        reject(err)
      }
    })
  })
}

function fileNameFromBlob(file) {
  return (file && file.name) || 'file'
}

export default request
