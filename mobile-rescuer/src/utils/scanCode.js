import { isDingTalk } from './dingtalk/env.js'
import { dingTalkScanQrCode } from './dingtalk/jsapi.js'

/**
 * Legacy H5 camera page / native uni.scanCode.
 * @returns {Promise<string>}
 */
function scanQrCodeLegacy() {
  return new Promise((resolve, reject) => {
    // #ifdef H5
    uni.navigateTo({
      url: '/pages/mine/scan',
      events: {
        success: (data) => {
          const text = (data && data.result ? data.result : '').trim()
          if (text) resolve(text)
          else reject(new Error('empty'))
        },
        cancel: () => reject(new Error('cancel'))
      },
      fail: (err) => reject(err || new Error('navigate fail'))
    })
    // #endif

    // #ifndef H5
    uni.scanCode({
      onlyFromCamera: false,
      scanType: ['qrCode', 'barCode'],
      success: (res) => {
        const text = (res.result || '').trim()
        if (text) resolve(text)
        else reject(new Error('empty'))
      },
      fail: (err) => reject(err || new Error('scan fail'))
    })
    // #endif
  })
}

/**
 * Cross-platform QR scan.
 * DingTalk: biz.util.scan (fallback to legacy on failure).
 * H5: camera page (html5-qrcode). Native: uni.scanCode.
 * @returns {Promise<string>} decoded text
 */
export function scanQrCode() {
  if (isDingTalk()) {
    return dingTalkScanQrCode().catch(() => scanQrCodeLegacy())
  }
  return scanQrCodeLegacy()
}
