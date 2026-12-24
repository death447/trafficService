<template>
  <view class="page">
    <view v-if="loading" class="muted center">加载中…</view>
    <view v-else-if="failed" class="muted center">加载失败</view>
    <view v-else-if="!yards.length" class="muted center">暂无停车场</view>
    <view v-else>
      <view class="card yard" v-for="yard in yards" :key="yard.missingLot ? 'missing' : yard.id" @click="openYard(yard)">
        <view class="row-between">
          <text class="name">{{ yard.name }}</text>
          <text class="total">{{ yard.total }}</text>
        </view>
        <view class="mini">
          <text>未出场 {{ yard.inYard }}</text>
          <text>已出场 {{ yard.out }}</text>
          <text>已清理 {{ yard.cleared }}</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { detainYards } from '../../api/detain'
import { requirePageAccess } from '../../utils/guard.js'

const loading = ref(true)
const failed = ref(false)
const yards = ref([])

onShow(() => {
  if (!requirePageAccess('parking')) return
  load()
})

async function load() {
  loading.value = true
  failed.value = false
  try {
    const res = await detainYards()
    yards.value = res.data || []
  } catch (_) {
    failed.value = true
  } finally {
    loading.value = false
  }
}

function openYard(yard) {
  const name = encodeURIComponent(yard.name || '')
  const missing = yard.missingLot ? '1' : '0'
  const lotId = yard.id == null ? '' : yard.id
  const query = `lotId=${lotId}&missing=${missing}&name=${name}&inYard=${yard.inYard || 0}&out=${yard.out || 0}&cleared=${yard.cleared || 0}`
  uni.navigateTo({ url: `/pages/detain/yard-cars?${query}` })
}
</script>

<style scoped>
.center {
  text-align: center;
  padding: 80rpx 0;
}
.yard .name {
  font-size: 32rpx;
  font-weight: 600;
}
.yard .total {
  color: #2979ff;
  font-size: 34rpx;
  font-weight: 600;
}
.mini {
  display: flex;
  gap: 16rpx;
  margin-top: 16rpx;
  color: #666;
  font-size: 24rpx;
}
</style>
