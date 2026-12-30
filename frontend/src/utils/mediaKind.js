const IMAGE_EXT = /\.(jpe?g|png|gif|webp|bmp|heic|heif)$/i

function clean(value) {
  return String(value || '').split('?')[0].split('#')[0]
}

export function isImageMedia(path, name) {
  const named = clean(name)
  if (named) return IMAGE_EXT.test(named)
  return IMAGE_EXT.test(clean(path))
}

export function attachmentLabel(path, name) {
  const named = clean(name)
  const text = named || clean(path)
  const slash = Math.max(text.lastIndexOf('/'), text.lastIndexOf('\\'))
  const file = slash >= 0 ? text.slice(slash + 1) : text
  return file || '附件'
}
