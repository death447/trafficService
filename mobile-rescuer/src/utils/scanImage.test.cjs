const test = require('node:test')
const assert = require('node:assert/strict')
const { readJpegOrientation, scanRetryAngles } = require('./scanImage.js')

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
