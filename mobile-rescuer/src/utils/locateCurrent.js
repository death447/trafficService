import { hasAmapKey, loadAmap } from './amap.js'
import { citySearchToFix, resolveCurrentFix } from './locate.js'

function getBrowserPosition() {
  return new Promise((resolve, reject) => {
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        resolve({
          longitude: pos.coords.longitude,
          latitude: pos.coords.latitude,
          accuracy: pos.coords.accuracy,
          source: 'browser'
        })
      },
      (err) => reject(err),
      { enableHighAccuracy: true, timeout: 6000, maximumAge: 60000 }
    )
  })
}

async function getAmapPosition() {
  if (!hasAmapKey()) {
    throw new Error('missing-amap-key')
  }
  const AMap = await loadAmap()
  return new Promise((resolve, reject) => {
    AMap.plugin('AMap.Geolocation', () => {
      const geo = new AMap.Geolocation({
        enableHighAccuracy: true,
        timeout: 6000,
        convert: true,
        showButton: false,
        showMarker: false,
        showCircle: false,
        panToLocation: false,
        zoomToAccuracy: false
      })
      geo.getCurrentPosition((status, result) => {
        if (status === 'complete' && result && result.position) {
          resolve({
            longitude: result.position.lng,
            latitude: result.position.lat,
            accuracy: result.accuracy,
            address: result.formattedAddress || '',
            source: 'amap'
          })
          return
        }
        reject(new Error((result && (result.message || result.info)) || 'amap-locate-failed'))
      })
    })
  })
}

async function getCityPosition() {
  if (!hasAmapKey()) {
    throw new Error('missing-amap-key')
  }
  const AMap = await loadAmap()
  return new Promise((resolve, reject) => {
    AMap.plugin('AMap.CitySearch', () => {
      const citySearch = new AMap.CitySearch()
      citySearch.getLocalCity((status, result) => {
        if (status === 'complete' && result && (result.info === 'OK' || result.rectangle)) {
          const fix = citySearchToFix(result)
          if (fix) {
            resolve(fix)
            return
          }
        }
        reject(new Error((result && (result.info || result.message)) || 'city-locate-failed'))
      })
    })
  })
}

export function getCurrentFix() {
  return resolveCurrentFix({
    geolocation: typeof navigator !== 'undefined' ? navigator.geolocation : null,
    isSecureContext: typeof window !== 'undefined' ? window.isSecureContext : false,
    getBrowserPosition,
    getAmapPosition,
    getCityPosition
  })
}
