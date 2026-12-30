import test from 'node:test'
import assert from 'node:assert/strict'
import { isImageMedia, attachmentLabel } from './mediaKind.js'

test('image paths are previewed', () => {
  assert.equal(isImageMedia('detain/3/a.jpeg'), true)
  assert.equal(isImageMedia('detain/3/a.gif'), true)
})

test('other attachments are downloads', () => {
  assert.equal(isImageMedia('detain/3/note.pdf'), false)
  assert.equal(attachmentLabel('detain/3/note.pdf'), 'note.pdf')
})
