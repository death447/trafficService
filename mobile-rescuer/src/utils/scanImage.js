'use strict'

const MAX_SCAN_SIDE = 4096
const CAMERA_SCAN_MAX_SIDE = 2560

function readJpegOrientation(input) {
  const bytes = input instanceof Uint8Array ? input : Uint8Array.from(input || [])
  if (bytes.length < 4 || bytes[0] !== 0xff || bytes[1] !== 0xd8) return 1
  let offset = 2
  while (offset + 4 <= bytes.length) {
    if (bytes[offset] !== 0xff) break
    const marker = bytes[offset + 1]
    const size = (bytes[offset + 2] << 8) | bytes[offset + 3]
    if (marker === 0xe1 && offset + 2 + size <= bytes.length) {
      const start = offset + 4
      const isExif =
        bytes[start] === 0x45 &&
        bytes[start + 1] === 0x78 &&
        bytes[start + 2] === 0x69 &&
        bytes[start + 3] === 0x66
      if (isExif) {
        const tiff = start + 6
        const little = bytes[tiff] === 0x49 && bytes[tiff + 1] === 0x49
        const read16 = (at) =>
          little ? bytes[at] | (bytes[at + 1] << 8) : (bytes[at] << 8) | bytes[at + 1]
        const read32 = (at) =>
          little
            ? bytes[at] | (bytes[at + 1] << 8) | (bytes[at + 2] << 16) | (bytes[at + 3] << 24)
            : (bytes[at] << 24) | (bytes[at + 1] << 16) | (bytes[at + 2] << 8) | bytes[at + 3]
        const ifd = tiff + read32(tiff + 4)
        const count = read16(ifd)
        for (let i = 0; i < count; i++) {
          const entry = ifd + 2 + i * 12
          if (read16(entry) === 0x0112) {
            const value = read16(entry + 8)
            return value >= 1 && value <= 8 ? value : 1
          }
        }
      }
    }
    if (marker === 0xda) break
    offset += 2 + size
  }
  return 1
}

function scanRetryAngles() {
  return [0, 90, 270, 180]
}

function scanMaxSide() {
  return MAX_SCAN_SIDE
}

function scanOriginalFirst() {
  return true
}

function scanRecoverSteps() {
  return [
    { crop: 1, scale: 1 },
    { crop: 0.5, scale: 3 }
  ]
}

function cameraInputAttrs() {
  return { accept: 'image/*', capture: 'environment' }
}

function createCameraInput(doc) {
  const attrs = cameraInputAttrs()
  const input = doc.createElement('input')
  input.type = 'file'
  input.accept = attrs.accept
  input.setAttribute('capture', attrs.capture)
  doc.body.appendChild(input)
  return input
}

function cameraScanSize(width, height, maxSide = CAMERA_SCAN_MAX_SIDE) {
  const longest = Math.max(width || 0, height || 0, 1)
  const scale = Math.min(1, maxSide / longest)
  return {
    width: Math.max(1, Math.round((width || 1) * scale)),
    height: Math.max(1, Math.round((height || 1) * scale))
  }
}

function canvasToJpegFile(canvas, name) {
  return new Promise((resolve, reject) => {
    canvas.toBlob(
      (blob) => {
        if (!blob) {
          reject(new Error('scan image encode failed'))
          return
        }
        resolve(new File([blob], name || 'camera-scan.jpg', { type: 'image/jpeg' }))
      },
      'image/jpeg',
      0.92
    )
  })
}

async function loadOrientedBitmap(file) {
  if (typeof createImageBitmap === 'function') {
    try {
      return await createImageBitmap(file, { imageOrientation: 'from-image' })
    } catch (_) {}
  }
  const url = URL.createObjectURL(file)
  const image = new Image()
  image.src = url
  await image.decode()
  image._scanUrl = url
  return image
}

async function normalizeScanFile(file) {
  const bitmap = await loadOrientedBitmap(file)
  const size = cameraScanSize(bitmap.width, bitmap.height)
  const canvas = document.createElement('canvas')
  canvas.width = size.width
  canvas.height = size.height
  const ctx = canvas.getContext('2d')
  ctx.fillStyle = '#ffffff'
  ctx.fillRect(0, 0, canvas.width, canvas.height)
  ctx.drawImage(bitmap, 0, 0, canvas.width, canvas.height)
  if (typeof bitmap.close === 'function') bitmap.close()
  if (bitmap._scanUrl) URL.revokeObjectURL(bitmap._scanUrl)
  return canvasToJpegFile(canvas, 'camera-scan.jpg')
}

function canvasToPngFile(canvas, name) {
  return new Promise((resolve, reject) => {
    canvas.toBlob(
      (blob) => {
        if (!blob) {
          reject(new Error('scan image encode failed'))
          return
        }
        resolve(new File([blob], name || 'qr-scan.png', { type: 'image/png' }))
      },
      'image/png'
    )
  })
}

async function loadScanBitmap(blob) {
  const url = URL.createObjectURL(blob)
  try {
    const image = new Image()
    image.src = url
    await image.decode()
    return image
  } finally {
    URL.revokeObjectURL(url)
  }
}

function drawRotated(source, angle) {
  const width = source.width
  const height = source.height
  const swap = angle % 180 !== 0
  const canvas = document.createElement('canvas')
  canvas.width = swap ? height : width
  canvas.height = swap ? width : height
  const ctx = canvas.getContext('2d')
  ctx.fillStyle = '#ffffff'
  ctx.fillRect(0, 0, canvas.width, canvas.height)
  ctx.translate(canvas.width / 2, canvas.height / 2)
  ctx.rotate((angle * Math.PI) / 180)
  ctx.drawImage(source, -width / 2, -height / 2)
  return canvas
}

function drawScaled(source) {
  const width = source.width
  const height = source.height
  const scale = Math.min(1, MAX_SCAN_SIDE / Math.max(width, height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.max(1, Math.round(width * scale))
  canvas.height = Math.max(1, Math.round(height * scale))
  const ctx = canvas.getContext('2d')
  ctx.fillStyle = '#ffffff'
  ctx.fillRect(0, 0, canvas.width, canvas.height)
  ctx.drawImage(source, 0, 0, canvas.width, canvas.height)
  return canvas
}

function drawCropScaled(source, crop, scale) {
  const cropWidth = Math.max(1, Math.round(source.width * crop))
  const cropHeight = Math.max(1, Math.round(source.height * crop))
  const sx = Math.round((source.width - cropWidth) / 2)
  const sy = Math.round((source.height - cropHeight) / 2)
  let width = Math.max(1, Math.round(cropWidth * scale))
  let height = Math.max(1, Math.round(cropHeight * scale))
  const cap = Math.min(1, MAX_SCAN_SIDE / Math.max(width, height))
  width = Math.max(1, Math.round(width * cap))
  height = Math.max(1, Math.round(height * cap))
  const canvas = document.createElement('canvas')
  canvas.width = width
  canvas.height = height
  const ctx = canvas.getContext('2d')
  ctx.fillStyle = '#ffffff'
  ctx.fillRect(0, 0, width, height)
  ctx.imageSmoothingEnabled = scale === 1
  ctx.drawImage(source, sx, sy, cropWidth, cropHeight, 0, 0, width, height)
  return canvas
}

async function decodeScanFile(scanner, file) {
  const blob = file instanceof Blob ? file : null
  if (!blob) throw new Error('scan file missing')
  let lastError = null
  if (scanOriginalFirst() && file instanceof File) {
    try {
      return await scanner.scanFile(file, true)
    } catch (e) {
      lastError = e
    }
  }
  const bitmap = await loadScanBitmap(blob)
  const base = drawScaled(bitmap)
  if (typeof bitmap.close === 'function') bitmap.close()
  for (const angle of scanRetryAngles()) {
    const rotated = angle === 0 ? base : drawRotated(base, angle)
    for (const step of scanRecoverSteps()) {
      if (angle !== 0 && step.crop !== 1) continue
      const canvas = step.crop === 1 && step.scale === 1
        ? rotated
        : drawCropScaled(rotated, step.crop, step.scale)
      const candidate = await canvasToPngFile(canvas, 'qr-scan.png')
      try {
        return await scanner.scanFile(candidate, false)
      } catch (e) {
        lastError = e
      }
    }
  }
  throw lastError || new Error('scan decode failed')
}

module.exports = {
  readJpegOrientation,
  scanRetryAngles,
  scanMaxSide,
  scanOriginalFirst,
  scanRecoverSteps,
  cameraInputAttrs,
  createCameraInput,
  cameraScanSize,
  normalizeScanFile,
  decodeScanFile
}
