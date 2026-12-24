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
import { decodeScanFile } from '../../utils/scanImage.js'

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
    ? '请拍摄或选择吊牌照片，识别条形码或二维码。'
    : '将吊牌条形码或二维码置于框内。'
))

let scanner = null
let finished = false
let eventChannel = null

const instance = getCurrentInstance()

onLoad(() => {
  const proxy = instance?.proxy
  eventChannel = proxy && typeof proxy.getOpenerEventChannel === 'function'
    ? proxy.getOpenerEventChannel()
    : null
})

onReady(() => {
  if (liveCameraReady) startCamera()
})

onHide(() => {
  stopCamera()
})

onUnload(() => {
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

async function onCapture() {
  try {
    const paths = await chooseImage({
      count: 1,
      sizeType: ['compressed'],
      sourceType: ['camera']
    })
    await decodePath(paths[0])
  } catch (error) {
    if (isChooseCancel(error)) return
    if (String((error && error.message) || '').includes('HEIC')) return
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
  const name = 'qr-scan.jpg'
  if (typeof File !== 'undefined') {
    return new File([blob], name, { type: blob.type || 'image/jpeg' })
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
