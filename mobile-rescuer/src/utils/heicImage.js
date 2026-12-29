'use strict'

const HEIC_BRANDS = ['heic', 'heix', 'heif', 'hevc', 'hevx', 'heim', 'heis', 'mif1', 'msf1']

function asBytes(header) {
  if (!header) return null
  if (header instanceof Uint8Array) return header
  if (typeof Buffer !== 'undefined' && Buffer.isBuffer(header)) return header
  if (Array.isArray(header)) return Uint8Array.from(header)
  return null
}

function hasHeicBrand(header) {
  const bytes = asBytes(header)
  if (!bytes || bytes.length < 12) return false
  const box = String.fromCharCode(bytes[4], bytes[5], bytes[6], bytes[7])
  if (box !== 'ftyp') return false
  const brand = String.fromCharCode(bytes[8], bytes[9], bytes[10], bytes[11]).toLowerCase()
  return HEIC_BRANDS.includes(brand)
}

function isHeicImage(file = {}, header) {
  const name = String(file.name || file.path || '').toLowerCase()
  const type = String(file.type || '').toLowerCase()
  if (name.endsWith('.heic') || name.endsWith('.heif')) return true
  if (type.includes('heic') || type.includes('heif')) return true
  return hasHeicBrand(header)
}

async function convertHeicToJpegBlob(blob) {
  const mod = await import('heic2any')
  const heic2any = mod.default || mod
  const result = await heic2any({
    blob,
    toType: 'image/jpeg',
    quality: 0.9
  })
  return Array.isArray(result) ? result[0] : result
}

async function prepareUploadFile(file) {
  if (!file || typeof file.slice !== 'function') return file
  const header = new Uint8Array(await file.slice(0, 16).arrayBuffer())
  if (!isHeicImage(file, header)) return file
  const jpeg = await convertHeicToJpegBlob(file)
  if (typeof File !== 'undefined') {
    return new File([jpeg], 'photo.jpg', { type: 'image/jpeg' })
  }
  return jpeg
}

async function prepareUploadPath(filePath) {
  if (!filePath || typeof fetch !== 'function' || typeof URL === 'undefined') {
    return filePath
  }
  const response = await fetch(filePath)
  const blob = await response.blob()
  const header = new Uint8Array(await blob.slice(0, 16).arrayBuffer())
  if (!isHeicImage(blob, header)) {
    return filePath
  }
  const jpeg = await convertHeicToJpegBlob(blob)
  const file = typeof File !== 'undefined'
    ? new File([jpeg], 'photo.jpg', { type: 'image/jpeg' })
    : jpeg
  return URL.createObjectURL(file)
}

module.exports = {
  isHeicImage,
  prepareUploadFile,
  prepareUploadPath
}
