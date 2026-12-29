<template>
  <view class="page">
    <view class="card">
      <view class="field">
        <view class="field-label">入场编号、车牌号或扣押编号</view>
        <input
          class="field-input"
          v-model="payload"
          placeholder="输入入场编号、车牌号或扣押编号"
          confirm-type="search"
          @confirm="onFind"
        />
      </view>
      <view class="btn-primary" @click="onFind">查找</view>
      <view class="btn-ghost scan-btn" :class="{ 'btn-disabled': scanning }" @click="onScan">
        {{ scanning ? '扫码中…' : '扫码' }}
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { listDetains } from '../../api/detain'
import { requirePageAccess } from '../../utils/guard.js'
import { confirmInputValue, matchHangtag, normalizeHangtagText } from '../../utils/workspace.js'
import { scanQrCode } from '../../utils/scanCode'

const payload = ref('')
const scanning = ref(false)
const mode = ref('')

onLoad((query) => {
  mode.value = query.mode === 'exit' || query.mode === 'clear' ? query.mode : ''
  if (mode.value === 'exit') uni.setNavigationBarTitle({ title: '扫码出库' })
  if (mode.value === 'clear') uni.setNavigationBarTitle({ title: '扫码清理' })
})

onShow(() => {
  if (!requirePageAccess('parking')) return
})

async function lookup(raw) {
  const text = normalizeHangtagText(raw)
  const pre = matchHangtag([], text)
  if (pre.kind === 'empty') {
    uni.showToast({ title: '请输入入场编号、车牌号或扣押编号', icon: 'none' })
    return
  }
  if (pre.kind === 'bind-qr') {
    uni.showToast({ title: '请扫描吊牌二维码', icon: 'none' })
    return
  }
  try {
    const res = await listDetains({ keyword: text, page: 1, size: 20 })
    const list = res.data?.list || []
    const exact = list.filter((row) => sameCode(row?.detainNo, text) || sameCode(row?.entryNo, text) || sameCode(row?.plateNo, text))
    const hits = exact.length ? exact : list
    if (hits.length === 1) {
      const modeQuery = mode.value ? `&mode=${mode.value}` : ''
      uni.navigateTo({ url: `/pages/detain/detail?id=${hits[0].id}${modeQuery}` })
      return
    }
    if (hits.length > 1) {
      uni.showToast({ title: '匹配到多条，请在列表里继续搜', icon: 'none' })
      return
    }
    uni.showToast({ title: '未找到扣留记录', icon: 'none' })
  } catch (_) {}
}

function sameCode(value, text) {
  return normalizeHangtagText(value) === text
}

function onFind(e) {
  const text = confirmInputValue(e, payload.value)
  payload.value = text
  lookup(text)
}

async function onScan() {
  if (scanning.value) return
  scanning.value = true
  try {
    const text = normalizeHangtagText(await scanQrCode())
    payload.value = text
    await lookup(text)
  } catch (e) {
    const msg = (e && e.message) || ''
    if (msg !== 'cancel') {
      uni.showToast({ title: msg === 'empty' ? '未识别到条形码或二维码' : '扫码失败', icon: 'none' })
    }
  } finally {
    scanning.value = false
  }
}
</script>

<style scoped>
.scan-btn {
  margin-top: 20rpx;
}
</style>
