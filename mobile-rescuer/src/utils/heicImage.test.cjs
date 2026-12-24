const test = require('node:test')
const assert = require('node:assert/strict')
const { isHeicImage } = require('./heicImage.js')

test('detects HEIC by filename, mime type, and ftyp brand', () => {
  assert.equal(isHeicImage({ name: 'IMG_0001.HEIC', type: '' }), true)
  assert.equal(isHeicImage({ name: 'photo.heif', type: '' }), true)
  assert.equal(isHeicImage({ name: 'blob', type: 'image/heic' }), true)
  assert.equal(isHeicImage({ name: 'a.jpg', type: 'image/jpeg' }), false)

  const header = Buffer.alloc(16)
  header.write('ftyp', 4)
  header.write('heic', 8)
  assert.equal(isHeicImage({ name: 'blob', type: '' }, header), true)
})
