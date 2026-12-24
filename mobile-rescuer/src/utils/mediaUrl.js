'use strict'

function stripApiSuffix(apiBase) {
  return String(apiBase || '')
    .replace(/\/$/, '')
    .replace(/\/api\/?$/, '')
}

function buildMediaUrl(filePath, { apiBase, pageOrigin } = {}) {
  if (!filePath) return ''
  if (/^https?:\/\//i.test(filePath)) return filePath
  const path = String(filePath).replace(/^\/+/, '')
  const uploadOrigin = stripApiSuffix(apiBase) || String(pageOrigin || '').replace(/\/$/, '')
  return `${uploadOrigin}/uploads/${path}`
}

module.exports = {
  buildMediaUrl
}
