'use strict'

/**
 * Detect DingTalk runtime from a UA string (injectable for tests).
 * @param {string} [ua]
 * @returns {boolean}
 */
function detectDingTalk(ua) {
  return typeof ua === 'string' && ua.includes('DingTalk')
}

/**
 * Whether the current browser/userAgent is DingTalk.
 * @returns {boolean}
 */
function isDingTalk() {
  const ua =
    (typeof navigator !== 'undefined' && navigator.userAgent) ||
    (typeof globalThis !== 'undefined' && globalThis.navigator && globalThis.navigator.userAgent) ||
    ''
  return detectDingTalk(ua)
}

module.exports = {
  detectDingTalk,
  isDingTalk
}
