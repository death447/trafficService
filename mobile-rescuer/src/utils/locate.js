'use strict'

function canUseBrowserGeolocation({ geolocation, isSecureContext } = {}) {
  return Boolean(geolocation) && isSecureContext === true
}

function parseAmapRectangle(rectangle) {
  const text = String(rectangle || '').trim()
  const match = text.match(
    /^(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?);(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)$/
  )
  if (!match) return null
  const lng1 = Number(match[1])
  const lat1 = Number(match[2])
  const lng2 = Number(match[3])
  const lat2 = Number(match[4])
  if (![lng1, lat1, lng2, lat2].every(Number.isFinite)) return null
  return {
    longitude: (lng1 + lng2) / 2,
    latitude: (lat1 + lat2) / 2
  }
}

function citySearchToFix(result) {
  const point = parseAmapRectangle(result && result.rectangle)
  if (!point) return null
  const province = String((result && result.province) || '').trim()
  const city = String((result && result.city) || '').trim()
  const address = `${province}${city}`
  return {
    longitude: point.longitude,
    latitude: point.latitude,
    accuracy: 20000,
    address,
    source: 'ip-city'
  }
}

async function resolveCurrentFix(deps) {
  const errors = []
  if (canUseBrowserGeolocation(deps) && typeof deps.getBrowserPosition === 'function') {
    try {
      return await deps.getBrowserPosition()
    } catch (err) {
      errors.push(err)
    }
  }
  if (typeof deps.getAmapPosition === 'function') {
    try {
      return await deps.getAmapPosition()
    } catch (err) {
      errors.push(err)
    }
  }
  if (typeof deps.getCityPosition === 'function') {
    try {
      const cityFix = await deps.getCityPosition()
      if (cityFix) return cityFix
    } catch (err) {
      errors.push(err)
    }
  }
  const last = errors[errors.length - 1]
  throw last || new Error('locate-failed')
}

module.exports = {
  canUseBrowserGeolocation,
  parseAmapRectangle,
  citySearchToFix,
  resolveCurrentFix
}
