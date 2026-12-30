const test = require('node:test')
const assert = require('node:assert/strict')
const { isImageMedia, attachmentLabel } = require('./mediaKind.js')

test('jpg png gif webp bmp and heic count as images', () => {
  assert.equal(isImageMedia('detain/1/a.JPG'), true)
  assert.equal(isImageMedia('a.png'), true)
  assert.equal(isImageMedia('a.gif'), true)
  assert.equal(isImageMedia('a.webp'), true)
  assert.equal(isImageMedia('a.bmp'), true)
  assert.equal(isImageMedia('a.heic'), true)
})

test('pdf and files without an image extension are downloads', () => {
  assert.equal(isImageMedia('detain/1/note.pdf'), false)
  assert.equal(isImageMedia('detain/1/clip.mp4'), false)
  assert.equal(isImageMedia('blob:http://localhost/abc'), false)
})

test('local blob uses the picked file name', () => {
  assert.equal(isImageMedia('blob:http://localhost/abc', '现场.gif'), true)
  assert.equal(isImageMedia('blob:http://localhost/abc', '说明.pdf'), false)
})

test('attachment label uses the stored file name', () => {
  assert.equal(attachmentLabel('detain/12/1735.pdf'), '1735.pdf')
  assert.equal(attachmentLabel(''), '附件')
})
