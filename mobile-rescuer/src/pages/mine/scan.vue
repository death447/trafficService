<template>
  <view class="page scan-page">
    <view class="tip muted">{{ tip }}</view>
    <div id="qr-reader" class="reader" :class="{ compact: !showReader }"></div>
    <view v-if="status" class="status muted">{{ status }}</view>
    <view class="actions">
      <view v-if="showCapture" class="btn-primary" @click="onCapture">拍照识别</view>
      <view class="btn-ghost" :class="{ 'album-gap': showCapture }" @click="onPickImage">从相册选择</view>
      <view class="btn-danger" style="margin-top: 20rpx" @click="onCancel">取消</view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, getCurrentInstance } from 'vue'
import { onLoad, onReady, onUnload, onHide } from '@dcloudio/uni-app'
import { Html5Qrcode, Html5QrcodeSupportedFormats } from 'html5-qrcode'
import { chooseImage } from '../../utils/chooseImage.js'
import { canUseLiveCamera, readLiveCameraEnv } from '../../utils/liveCamera.js'
import { createCameraInput, decodeScanFile, normalizeScanFile } from '../../utils/scanImage.js'
import { prepareUploadFile } from '../../utils/heicImage.js'
import { isDingTalk } from '../../utils/dingtalk/env.js'

const scanFormats = [
  Html5QrcodeSupportedFormats.QR_CODE,
  Html5QrcodeSupportedFormats.CODE_128
]

const liveCameraReady = canUseLiveCamera(readLiveCameraEnv())
const cameraFailed = ref(!liveCameraReady)
const status = ref(liveCameraReady ? '正在打开摄像头…' : '请点击拍照识别，或从相册选择')
const showReader = computed(() => liveCameraReady && !cameraFailed.value)
const showCapture = computed(() => cameraFailed.value)
const tip = computed(() => (
  showCapture.value
    ? '请靠近吊牌，拍清楚条形码或二维码。'
    : '将吊牌条形码或二维码置于框内。'
))

let scanner = null
let finished = false
let eventChannel = null
let cameraInput = null
let waitingCamera = false
let cameraWaitTimer = null

const instance = getCurrentInstance()

onLoad(() => {
  const proxy = instance?.proxy
  eventChannel = proxy && typeof proxy.getOpenerEventChannel === 'function'
    ? proxy.getOpenerEventChannel()
    : null
})

onReady(() => {
  mountCameraInput()
  if (liveCameraReady) startCamera()
})

onHide(() => {
  stopCamera()
})

onUnload(() => {
  clearCameraWait()
  if (typeof document !== 'undefined') {
    document.removeEventListener('visibilitychange', onCameraVisible)
  }
  if (cameraInput && cameraInput.parentNode) cameraInput.parentNode.removeChild(cameraInput)
  cameraInput = null
  stopCamera()
})

async function startCamera() {
  try {
    await stopCamera()
    scanner = new Html5Qrcode('qr-reader', {
      formatsToSupport: scanFormats,
      useBarCodeDetectorIfSupported: true
    })
    await scanner.start(
      { facingMode: 'environment' },
      {
        fps: 8,
        qrbox: (viewfinderWidth, viewfinderHeight) => ({
          width: Math.floor(viewfinderWidth * 0.92),
          height: Math.floor(viewfinderHeight * 0.62)
        })
      },
      (decodedText) => {
        emitSuccess(decodedText)
      },
      () => {}
    )
    cameraFailed.value = false
    status.value = '请对准条形码或二维码'
  } catch (e) {
    cameraFailed.value = true
    status.value = '实时预览不可用，请拍照识别或从相册选择'
    uni.showToast({ title: '请改用拍照识别', icon: 'none' })
  }
}

async function stopCamera() {
  if (!scanner) return
  try {
    if (scanner.isScanning) {
      await scanner.stop()
    }
    scanner.clear()
  } catch (_) {}
  scanner = null
}

async function emitSuccess(text) {
  if (finished) return
  const result = (text || '').trim()
  if (!result) return
  finished = true
  await stopCamera()
  if (eventChannel) {
    eventChannel.emit('success', { result })
  }
  uni.navigateBack()
}

function onCancel() {
  if (finished) return
  finished = true
  stopCamera().finally(() => {
    if (eventChannel) eventChannel.emit('cancel')
    uni.navigateBack()
  })
}

async function decodePath(path) {
  if (!path) return
  status.value = '正在识别…'
  try {
    await stopCamera()
    const file = await pathToFile(path)
    const reader = new Html5Qrcode('qr-reader', {
      formatsToSupport: scanFormats,
      useBarCodeDetectorIfSupported: true
    })
    scanner = reader
    const decoded = await decodeScanFile(reader, file)
    await emitSuccess(decoded)
  } catch (_) {
    status.value = '未识别到条形码或二维码，请重试或手输'
    uni.showToast({ title: '未识别到条形码或二维码', icon: 'none' })
    finished = false
    if (liveCameraReady && !cameraFailed.value) startCamera()
    else status.value = '请点击拍照识别，或从相册选择'
  }
}

function isChooseCancel(error) {
  const message = String((error && (error.errMsg || error.message)) || error || '')
  return /cancel/i.test(message)
}

function clearCameraWait() {
  waitingCamera = false
  if (cameraWaitTimer) {
    clearTimeout(cameraWaitTimer)
    cameraWaitTimer = null
  }
}

function mountCameraInput() {
  if (cameraInput || typeof document === 'undefined' || isDingTalk()) return
  cameraInput = createCameraInput(document)
  cameraInput.style.position = 'fixed'
  cameraInput.style.left = '0'
  cameraInput.style.top = '0'
  cameraInput.style.width = '1px'
  cameraInput.style.height = '1px'
  cameraInput.style.opacity = '0'
  cameraInput.addEventListener('cancel', () => {
    clearCameraWait()
    status.value = '请点击拍照识别，或从相册选择'
  })
  cameraInput.addEventListener('change', () => {
    const file = cameraInput.files && cameraInput.files[0]
    clearCameraWait()
    if (!file) {
      status.value = '没有收到照片，请重试或从相册选择'
      uni.showToast({ title: '没有收到照片，请重试或从相册选择', icon: 'none' })
      return
    }
    decodeCameraFile(file)
  })
  document.addEventListener('visibilitychange', onCameraVisible)
}

function onCameraVisible() {
  if (document.visibilityState !== 'visible' || !waitingCamera) return
  if (cameraWaitTimer) clearTimeout(cameraWaitTimer)
  cameraWaitTimer = setTimeout(() => {
    if (!waitingCamera) return
    clearCameraWait()
    status.value = '没有收到照片，请重试或从相册选择'
    uni.showToast({ title: '没有收到照片，请重试或从相册选择', icon: 'none' })
  }, 4000)
}

async function decodeCameraFile(file) {
  status.value = '正在识别…'
  let timedOut = false
  const timer = setTimeout(() => {
    timedOut = true
    status.value = '识别时间过长，请改用相册'
    uni.showToast({ title: '识别时间过长，请改用相册', icon: 'none' })
  }, 12000)
  try {
    await stopCamera()
    let prepared = await prepareUploadFile(file)
    try {
      prepared = await normalizeScanFile(prepared)
    } catch (_) {}
    if (timedOut) return
    const reader = new Html5Qrcode('qr-reader', {
      formatsToSupport: scanFormats,
      useBarCodeDetectorIfSupported: true
    })
    scanner = reader
    const decoded = await decodeScanFile(reader, prepared)
    if (timedOut) return
    await emitSuccess(decoded)
  } catch (_) {
    if (timedOut) return
    status.value = '未识别到条形码或二维码，请重试或手输'
    uni.showToast({ title: '未识别到条形码或二维码', icon: 'none' })
    finished = false
    if (liveCameraReady && !cameraFailed.value) startCamera()
    else status.value = '请点击拍照识别，或从相册选择'
  } finally {
    clearTimeout(timer)
  }
}

async function onCapture() {
  status.value = '正在打开相机…'
  try {
    if (isDingTalk() || !cameraInput) {
      const paths = await chooseImage({
        count: 1,
        sizeType: ['compressed'],
        sourceType: ['camera']
      })
      const file = await pathToFile(paths[0])
      await decodeCameraFile(file)
      return
    }
    waitingCamera = true
    cameraInput.value = ''
    cameraInput.click()
  } catch (error) {
    clearCameraWait()
    if (isChooseCancel(error)) {
      status.value = '请点击拍照识别，或从相册选择'
      return
    }
    if (String((error && error.message) || '').includes('HEIC')) return
    status.value = '拍照失败，请重试或从相册选择'
    uni.showToast({ title: '拍照失败，请重试', icon: 'none' })
  }
}

async function onPickImage() {
  try {
    const paths = await chooseImage({
      count: 1,
      sizeType: ['compressed'],
      sourceType: ['album']
    })
    await decodePath(paths[0])
  } catch (error) {
    if (isChooseCancel(error)) return
    if (String((error && error.message) || '').includes('HEIC')) return
    uni.showToast({ title: '选图失败，请重试', icon: 'none' })
  }
}

async function pathToFile(path) {
  const response = await fetch(path)
  const blob = await response.blob()
  const type = blob.type || 'image/jpeg'
  const name = type.includes('png') ? 'qr-scan.png' : 'qr-scan.jpg'
  if (typeof File !== 'undefined') {
    return new File([blob], name, { type })
  }
  return blob
}
</script>

<style scoped>
.scan-page {
  padding-bottom: 40rpx;
}
.tip {
  margin-bottom: 20rpx;
  line-height: 1.5;
}
.reader {
  width: 100%;
  min-height: 420px;
  overflow: hidden;
  border-radius: 16rpx;
  background: #111;
}
.reader.compact {
  min-height: 8px;
  height: 8px;
  background: transparent;
}
.status {
  margin-top: 16rpx;
  text-align: center;
}
.actions {
  margin-top: 28rpx;
}
.album-gap {
  margin-top: 20rpx;
}
</style>
