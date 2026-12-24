const test = require('node:test')
const assert = require('node:assert/strict')
const { buildMediaUrl } = require('./mediaUrl.js')

test('production H5 uses site origin so /h5/ base does not swallow uploads', () => {
  assert.equal(
    buildMediaUrl('detain/32768/1798015679144.jpg', {
      apiBase: '/api',
      pageOrigin: 'http://61.153.237.2:8081'
    }),
    'http://61.153.237.2:8081/uploads/detain/32768/1798015679144.jpg'
  )
})

test('LAN API base keeps backend origin', () => {
  assert.equal(
    buildMediaUrl('detain/1/a.jpg', {
      apiBase: 'http://192.168.0.107:8080/api',
      pageOrigin: 'http://192.168.0.107:5174'
    }),
    'http://192.168.0.107:8080/uploads/detain/1/a.jpg'
  )
})

test('absolute http path is unchanged', () => {
  assert.equal(
    buildMediaUrl('https://cdn.example/a.jpg', {
      apiBase: '/api',
      pageOrigin: 'http://example.com'
    }),
    'https://cdn.example/a.jpg'
  )
})

test('empty path stays empty', () => {
  assert.equal(buildMediaUrl('', { apiBase: '/api', pageOrigin: 'http://example.com' }), '')
})
