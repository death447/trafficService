const test = require('node:test')
const assert = require('node:assert/strict')
const {
  canUseBrowserGeolocation,
  parseAmapRectangle,
  citySearchToFix,
  resolveCurrentFix
} = require('./locate.js')

test('browser geolocation needs a secure context', () => {
  assert.equal(canUseBrowserGeolocation({ geolocation: {}, isSecureContext: true }), true)
  assert.equal(canUseBrowserGeolocation({ geolocation: {}, isSecureContext: false }), false)
  assert.equal(canUseBrowserGeolocation({ geolocation: null, isSecureContext: true }), false)
})

test('parseAmapRectangle uses the rectangle center', () => {
  const point = parseAmapRectangle('120.6058502,30.61248612;120.9298825,30.86848863')
  assert.ok(point)
  assert.equal(Number(point.longitude.toFixed(6)), 120.767866)
  assert.equal(Number(point.latitude.toFixed(6)), 30.740487)
})

test('parseAmapRectangle rejects bad input', () => {
  assert.equal(parseAmapRectangle(''), null)
  assert.equal(parseAmapRectangle('嘉兴'), null)
})

test('citySearchToFix builds a coarse Jiaxing fix', () => {
  const fix = citySearchToFix({
    province: '浙江省',
    city: '嘉兴市',
    rectangle: '120.6058502,30.61248612;120.9298825,30.86848863'
  })
  assert.equal(fix.address, '浙江省嘉兴市')
  assert.equal(fix.source, 'ip-city')
  assert.ok(fix.accuracy > 1000)
  assert.equal(Number(fix.longitude.toFixed(6)), 120.767866)
  assert.equal(Number(fix.latitude.toFixed(6)), 30.740487)
})

test('resolveCurrentFix skips browser GPS on HTTP and uses city search', async () => {
  const calls = []
  const fix = await resolveCurrentFix({
    isSecureContext: false,
    geolocation: {},
    getBrowserPosition: async () => {
      calls.push('browser')
      throw new Error('should-not-run')
    },
    getAmapPosition: async () => {
      calls.push('amap')
      throw new Error('Get ipLocation failed.Geolocation permission denied.')
    },
    getCityPosition: async () => {
      calls.push('city')
      return citySearchToFix({
        province: '浙江省',
        city: '嘉兴市',
        rectangle: '120.6058502,30.61248612;120.9298825,30.86848863'
      })
    }
  })
  assert.deepEqual(calls, ['amap', 'city'])
  assert.equal(fix.address, '浙江省嘉兴市')
  assert.equal(fix.source, 'ip-city')
})

test('resolveCurrentFix prefers browser GPS on HTTPS', async () => {
  const fix = await resolveCurrentFix({
    isSecureContext: true,
    geolocation: {},
    getBrowserPosition: async () => ({
      longitude: 120.75,
      latitude: 30.75,
      accuracy: 20,
      source: 'browser'
    }),
    getAmapPosition: async () => {
      throw new Error('should-not-run')
    },
    getCityPosition: async () => {
      throw new Error('should-not-run')
    }
  })
  assert.equal(fix.source, 'browser')
  assert.equal(fix.longitude, 120.75)
})
