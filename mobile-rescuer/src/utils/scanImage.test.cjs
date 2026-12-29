const test = require('node:test')
const assert = require('node:assert/strict')
const { readJpegOrientation, scanRetryAngles, scanMaxSide, scanOriginalFirst, scanRecoverSteps } = require('./scanImage.js')

function jpegWithOrientation(orientation) {
  const bytes = Buffer.alloc(40)
  bytes[0] = 0xff
  bytes[1] = 0xd8
  bytes[2] = 0xff
  bytes[3] = 0xe1
  bytes[4] = 0x00
  bytes[5] = 0x22
  bytes.write('Exif', 6)
  bytes[10] = 0x00
  bytes[11] = 0x00
  bytes[12] = 0x49
  bytes[13] = 0x49
  bytes[14] = 0x2a
  bytes[15] = 0x00
  bytes[16] = 0x08
  bytes[20] = 0x01
  bytes[22] = 0x12
  bytes[23] = 0x01
  bytes[24] = 0x03
  bytes[26] = 0x01
  bytes[30] = orientation
  return bytes
}

test('reads EXIF orientation from a JPEG APP1 segment', () => {
  assert.equal(readJpegOrientation(jpegWithOrientation(6)), 6)
  assert.equal(readJpegOrientation(jpegWithOrientation(1)), 1)
  assert.equal(readJpegOrientation(Buffer.from([0xff, 0xd8, 0xff, 0xd9])), 1)
})

test('retries decode at right-angle rotations after the original photo', () => {
  assert.deepEqual(scanRetryAngles(), [0, 90, 270, 180])
})

test('scans the original photo before canvas retries', () => {
  assert.equal(scanOriginalFirst(), true)
})

test('keeps a 4032 phone photo at its original size', () => {
  assert.equal(scanMaxSide() >= 4032, true)
  const phoneLongSide = 4032
  const scale = Math.min(1, scanMaxSide() / phoneLongSide)
  assert.equal(Math.round(phoneLongSide * scale), 4032)
})

test('retries a blurry hangtag photo with a center crop and upscale', () => {
  assert.deepEqual(scanRecoverSteps(), [
    { crop: 1, scale: 1 },
    { crop: 0.5, scale: 3 }
  ])
})

test('asks the phone camera for the rear camera', () => {
  const { cameraInputAttrs } = require('./scanImage.js')
  assert.deepEqual(cameraInputAttrs(), { accept: 'image/*', capture: 'environment' })
})

test('keeps the camera input on the page so the photo survives returning from the camera', () => {
  const { createCameraInput } = require('./scanImage.js')
  const body = { children: [] }
  const doc = {
    body,
    createElement() {
      return {
        type: '',
        accept: '',
        attrs: {},
        setAttribute(name, value) {
          this.attrs[name] = value
        },
        parent: null
      }
    }
  }
  body.appendChild = (node) => {
    node.parent = body
    body.children.push(node)
  }
  const input = createCameraInput(doc)
  assert.equal(input.parent, body)
  assert.equal(input.type, 'file')
  assert.equal(input.accept, 'image/*')
  assert.equal(input.attrs.capture, 'environment')
})

test('shrinks a full-size camera photo before decoding', () => {
  const { cameraScanSize } = require('./scanImage.js')
  assert.deepEqual(cameraScanSize(4032, 3024), { width: 2560, height: 1920 })
  assert.deepEqual(cameraScanSize(8064, 6048), { width: 2560, height: 1920 })
  assert.deepEqual(cameraScanSize(800, 600), { width: 800, height: 600 })
})
