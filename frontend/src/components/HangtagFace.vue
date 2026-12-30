<template>
  <article class="hangtag-face">
    <span class="hangtag-hole" aria-hidden="true"></span>
    <p class="hangtag-line hangtag-no">{{ display(record?.detainNo) }}</p>
    <p class="hangtag-line">{{ typeLine }}</p>
    <p class="hangtag-line hangtag-plate">{{ display(record?.plateNo) }}</p>
    <p class="hangtag-line">{{ display(record?.detainDept) }}</p>
    <p class="hangtag-line">{{ display(record?.entryNo) }}</p>
    <p class="hangtag-line hangtag-time">{{ formatTime(record?.inTime) }}</p>
    <canvas ref="qrCanvas" class="hangtag-qr" width="180" height="180"></canvas>
  </article>
</template>

<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import QRCode from 'qrcode'

const props = defineProps({
  record: { type: Object, default: null }
})

const qrCanvas = ref(null)

const typeLine = computed(() => {
  const parts = [props.record?.vehicleType, props.record?.brandModel]
    .map((value) => String(value || '').trim())
    .filter(Boolean)
  return parts.join(' ') || '—'
})

function display(value) {
  const text = String(value || '').trim()
  return text || '—'
}

function formatTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 19)
}

async function renderQr() {
  await nextTick()
  const canvas = qrCanvas.value
  const text = String(props.record?.detainNo || '').trim()
  if (!canvas) return
  const ctx = canvas.getContext('2d')
  if (!text) {
    if (ctx) ctx.clearRect(0, 0, canvas.width, canvas.height)
    return
  }
  await QRCode.toCanvas(canvas, text, {
    width: 180,
    margin: 0,
    errorCorrectionLevel: 'M'
  })
  canvas.style.removeProperty('width')
  canvas.style.removeProperty('height')
}

onMounted(() => {
  renderQr()
})

watch(
  () => props.record?.detainNo,
  () => {
    renderQr()
  }
)
</script>

<style scoped>
.hangtag-face {
  width: 50mm;
  height: 70mm;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 2.4mm 2.6mm 2.6mm;
  background: #fff;
  color: #111;
  border: 0.25mm solid #c8cdd3;
  border-radius: 2.2mm;
  font-family: Arial, "Microsoft YaHei", sans-serif;
  text-align: center;
  overflow: hidden;
}

.hangtag-hole {
  width: 2.4mm;
  height: 2.4mm;
  margin-bottom: 7.7mm;
  border: 0.3mm solid #8b9096;
  border-radius: 50%;
  background: #eef1f4;
  flex: none;
}

.hangtag-line {
  margin: 0;
  width: 100%;
  font-size: 2.5mm;
  line-height: 1.28;
  font-weight: 500;
  word-break: break-all;
}

.hangtag-no {
  font-size: 2.65mm;
  letter-spacing: 0.01em;
}

.hangtag-plate {
  font-weight: 700;
}

.hangtag-time {
  margin-bottom: 1.3mm;
}

.hangtag-qr {
  width: 26mm !important;
  height: 26mm !important;
  margin-top: 1.6mm;
  image-rendering: pixelated;
}
</style>
