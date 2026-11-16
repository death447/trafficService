import { getBoundVehicle, reportLocation } from '../api/rescuer'
import { getLocation } from './dingtalk/jsapi.js'
import { shouldStartGps } from './workspace.js'

const INTERVAL_MS = 30000
let timer = null
let running = false
let unboundNotified = false
let lastFailLogAt = 0

function hasToken() {
  return Boolean(uni.getStorageSync('token'))
}

function logFail(msg, detail) {
  const now = Date.now()
  // throttle console noise to once / 15s
  if (now - lastFailLogAt < 15000) return
  lastFailLogAt = now
  console.warn('[locationReporter]', msg, detail || '')
}

/**
 * DingTalk → device.geolocation.get; H5 → browser geolocation;
 * Native → uni.getLocation. See utils/dingtalk/jsapi.js getLocation.
 */
function getLocationOnce() {
  return getLocation()
}

async function tick() {
  if (!hasToken()) {
    stopLocationReporter()
    return
  }
  try {
    const bound = await getBoundVehicle({ showError: false })
    if (!bound?.data?.id) {
      if (!unboundNotified) {
        unboundNotified = true
        logFail('未绑定车辆，跳过上报')
      }
      return
    }
    unboundNotified = false
    const loc = await getLocationOnce()
    if (loc?.longitude == null || loc?.latitude == null) {
      logFail('定位结果无经纬度')
      return
    }
    await reportLocation(loc.longitude, loc.latitude, loc.accuracy)
  } catch (e) {
    const msg = e?.message || e?.errMsg || e?.code || String(e)
    if (typeof msg === 'string' && msg.includes('绑定')) {
      stopLocationReporter()
      return
    }
    logFail('本轮上报失败（定位或接口）', msg)
  }
}

export function startLocationReporter() {
  if (!hasToken()) return
  if (!shouldStartGps(uni.getStorageSync('workspace') || '')) {
    stopLocationReporter()
    return
  }
  // Restart-safe: ensure interval is active
  if (running && timer) {
    return
  }
  running = true
  tick()
  if (!timer) {
    timer = setInterval(tick, INTERVAL_MS)
  }
}

export function stopLocationReporter() {
  running = false
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}
