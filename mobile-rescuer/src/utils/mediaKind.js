'use strict'

const IMAGE_EXT = /\.(jpe?g|png|gif|webp|bmp|heic|heif)$/i

function clean(value) {
  return String(value || '').split('?')[0].split('#')[0]
}

function isImageMedia(path, name) {
  const named = clean(name)
  if (named) return IMAGE_EXT.test(named)
  return IMAGE_EXT.test(clean(path))
}

function attachmentLabel(path, name) {
  const named = clean(name)
  if (named) {
    const slash = Math.max(named.lastIndexOf('/'), named.lastIndexOf('\\'))
    return (slash >= 0 ? named.slice(slash + 1) : named) || '附件'
  }
  const text = clean(path)
  const slash = Math.max(text.lastIndexOf('/'), text.lastIndexOf('\\'))
  const file = slash >= 0 ? text.slice(slash + 1) : text
  return file || '附件'
}

module.exports = {
  isImageMedia,
  attachmentLabel
}
