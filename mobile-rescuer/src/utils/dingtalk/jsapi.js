import * as dd from 'dingtalk-jsapi'
import { fetchJsapiConfig } from '../../api/dingtalk'
import { isDingTalk } from './env.js'

const JS_API_LIST = [
  'device.geolocation.get',
  'biz.util.scan',
  'biz.util.chooseImage'
]

let readyPromise = null

/**
 * Non-DingTalk: resolve immediately.
 * DingTalk: fetch jsapi-config for current page URL, dd.config, then wait ready.
 * @returns {Promise<void>}
 */
export function ensureDingTalkReady() {
  if (!isDingTalk()) return Promise.resolve()
  if (readyPromise) return readyPromise

  readyPromise = (async () => {
    const href =
      (typeof location !== 'undefined' && location.href) ||
      (typeof window !== 'undefined' && window.location && window.location.href) ||
      ''
    const url = String(href).split('#')[0]
    const res = await fetchJsapiConfig(url)
    const cfg = res?.data || {}

    await new Promise((resolve, reject) => {
      let settled = false
      const ok = () => {
        if (settled) return
        settled = true
        resolve()
      }
      const fail = (err) => {
        if (settled) return
        settled = true
        reject(err || new Error('dd.config failed'))
      }

      try {
        dd.error(fail)
        dd.config({
          agentId: cfg.agentId,
          corpId: cfg.corpId,
          timeStamp: cfg.timeStamp,
          nonceStr: cfg.nonceStr,
          signature: cfg.signature,
          type: cfg.type == null ? 0 : cfg.type,
          jsApiList: JS_API_LIST
        })
        dd.ready(ok)
      } catch (e) {
        fail(e)
      }
    })
  })().catch((err) => {
    readyPromise = null
    throw err
  })

  return readyPromise
}

function isH5() {
  return typeof window !== 'undefined' && typeof document !== 'undefined'
}

/**
 * Browser H5 geolocation (must not use uni.getLocation — IP/map fallback toast).
 * @returns {Promise<{longitude:number,latitude:number,accuracy?:number}>}
 */
function getBrowserLocation() {
  if (!navigator.geolocation) {
    return Promise.reject(new Error('h5-no-geolocation'))
  }
  return new Promise((resolve, reject) => {
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        resolve({
          longitude: pos.coords.longitude,
          latitude: pos.coords.latitude,
          accuracy: pos.coords.accuracy
        })
      },
      (err) => reject(err),
      { enableHighAccuracy: false, timeout: 8000, maximumAge: 60000 }
    )
  })
}

function getUniLocation() {
  return new Promise((resolve, reject) => {
    uni.getLocation({
      type: 'gcj02',
      isHighAccuracy: true,
      highAccuracyExpireTime: 5000,
      success: (res) => resolve(res),
      fail: (err) => reject(err)
    })
  })
}

/**
 * DingTalk single-shot location via device.geolocation.get.
 * @returns {Promise<{longitude:number,latitude:number,accuracy?:number}>}
 */
async function getDingTalkLocation() {
  await ensureDingTalkReady()
  const res = await dd.device.geolocation.get({
    targetAccuracy: 200,
    coordinate: 1,
    withReGeocode: false,
    useCache: true
  })
  // Android <2.2 nested `location`; normalize for callers
  const loc = res?.location || res || {}
  const longitude = Number(loc.longitude)
  const latitude = Number(loc.latitude)
  if (!Number.isFinite(longitude) || !Number.isFinite(latitude)) {
    throw new Error('dingtalk-location-empty')
  }
  return {
    longitude,
    latitude,
    accuracy: loc.accuracy != null ? Number(loc.accuracy) : undefined
  }
}

/**
 * Unified location: DingTalk JSAPI, else H5 geolocation / native uni.getLocation.
 * @returns {Promise<{longitude:number,latitude:number,accuracy?:number}>}
 */
export function getLocation() {
  if (isDingTalk()) {
    return getDingTalkLocation()
  }
  if (isH5()) {
    return getBrowserLocation()
  }
  return getUniLocation()
}

/**
 * DingTalk biz.util.chooseImage → local path array for uploadFile.
 * @param {{ count?: number, sourceType?: string[] }} [options]
 * @returns {Promise<string[]>}
 */
export async function dingTalkChooseImage({ count = 1, sourceType = ['camera', 'album'] } = {}) {
  await ensureDingTalkReady()
  const res = await dd.biz.util.chooseImage({ count, sourceType })
  if (Array.isArray(res?.filePaths) && res.filePaths.length) {
    return res.filePaths
  }
  if (Array.isArray(res?.files)) {
    return res.files.map((f) => f?.path).filter(Boolean)
  }
  return []
}

/**
 * DingTalk QR scan via biz.util.scan.
 * @returns {Promise<string>}
 */
export async function dingTalkScanQrCode() {
  await ensureDingTalkReady()
  const res = await dd.biz.util.scan({ type: 'qrCode' })
  const text = String(res?.text || res?.code || '').trim()
  if (!text) throw new Error('empty')
  return text
}
