const test = require('node:test')
const assert = require('node:assert/strict')
const { isImageMedia } = require('./mediaKind.js')
const { pickedAttachment } = require('./pickedAttachment.js')

test('camera or album blob keeps the original image name so the preview can show the picture', () => {
  const item = pickedAttachment('blob:http://localhost/abc', { name: '现场.jpg', type: 'image/jpeg' })
  assert.equal(item.path, 'blob:http://localhost/abc')
  assert.equal(item.name, '现场.jpg')
  assert.equal(isImageMedia(item.path, item.name), true)
})

test('blob without a file name still uses a fallback label', () => {
  const item = pickedAttachment('blob:http://localhost/abc')
  assert.equal(item.name, 'abc')
  assert.equal(isImageMedia(item.path, item.name), false)
})
