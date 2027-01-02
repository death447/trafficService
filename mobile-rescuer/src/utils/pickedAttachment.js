'use strict'

function fileNameFromPath(path) {
  const text = String(path || '')
  const slash = Math.max(text.lastIndexOf('/'), text.lastIndexOf('\\'))
  return slash >= 0 ? text.slice(slash + 1) : text
}

function pickedAttachment(path, file) {
  const named = file && file.name ? String(file.name) : ''
  return {
    path,
    name: named || fileNameFromPath(path) || '附件',
    ...(file ? { file } : {})
  }
}

module.exports = {
  fileNameFromPath,
  pickedAttachment
}
