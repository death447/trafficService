'use strict'

function canUseLiveCamera({ isSecureContext, getUserMedia } = {}) {
  return isSecureContext === true && typeof getUserMedia === 'function'
}

function readLiveCameraEnv() {
  const mediaDevices = typeof navigator !== 'undefined' ? navigator.mediaDevices : null
  return {
    isSecureContext: typeof window !== 'undefined' ? window.isSecureContext === true : false,
    getUserMedia: mediaDevices && typeof mediaDevices.getUserMedia === 'function'
      ? mediaDevices.getUserMedia.bind(mediaDevices)
      : null
  }
}

module.exports = {
  canUseLiveCamera,
  readLiveCameraEnv
}
