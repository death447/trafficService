<template>
  <view class="page">
    <view class="counts">未出场 {{ inYard }} · 已出场 {{ outCount }} · 已清理 {{ cleared }}</view>
    <view class="status-row">
      <view
        v-for="(label, idx) in statusLabels"
        :key="label"
        class="status-chip"
        :class="{ on: statusIndex === idx }"
        @click="pickStatus(idx)"
      >{{ label }}</view>
    </view>
    <view v-if="loading && !list.length" class="muted center">加载中…</view>
    <view v-else-if="failed && !list.length" class="muted center">加载失败</view>
    <view v-else-if="!list.length" class="muted center">这个场暂无车辆</view>
    <view v-else>
      <view class="card item" v-for="item in list" :key="item.id" @click="goDetail(item.id)">
        <view class="row-between">
          <text class="plate">{{ item.plateNo || '无牌' }}</text>
          <text class="pill" :class="statusClass(item.status)">{{ statusText(item.status) }}</text>
        </view>
        <view class="sub">{{ [item.vehicleType, item.detainDept].filter(Boolean).join(' · ') || '-' }}</view>
        <view class="muted meta">入场 {{ item.entryNo || '-' }} · 扣押 {{ item.detainNo || '-' }}</view>
      </view>
      <view class="muted load-tip">
        {{ loading ? '加载中…' : (list.length >= total ? '没有更多了' : '上滑加载更多') }}
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onLoad, onReachBottom, onShow } from '@dcloudio/uni-app'
import { listDetains, listUnassignedDetains } from '../../api/detain'
import { requirePageAccess } from '../../utils/guard.js'

const lotId = ref('')
const missing = ref(false)
const inYard = ref(0)
const outCount = ref(0)
const cleared = ref(0)
const statusIndex = ref(0)
const statusValues = ['', 'IN_YARD', 'OUT', 'CLEARED']
const statusLabels = ['全部', '未出场', '已出场', '已清理']
const page = ref(1)
const total = ref(0)
const list = ref([])
const loading = ref(false)
const failed = ref(false)
const ready = ref(false)

onLoad((query) => {
  lotId.value = query.lotId || ''
  missing.value = query.missing === '1'
  inYard.value = Number(query.inYard) || 0
  outCount.value = Number(query.out) || 0
  cleared.value = Number(query.cleared) || 0
  const name = decodeName(query.name || '')
  if (name) {
    uni.setNavigationBarTitle({ title: name })
  }
  ready.value = true
  reload()
})

onShow(() => {
  if (!requirePageAccess('parking')) return
  if (!ready.value) return
  reload()
})

onReachBottom(() => {
  loadMore()
})

function decodeName(value) {
  let text = value || ''
  for (let i = 0; i < 2; i += 1) {
    try {
      const next = decodeURIComponent(text)
      if (next === text) break
      text = next
    } catch (_) {
      break
    }
  }
  return text
}

function statusText(status) {
  return { IN_YARD: '未出场', OUT: '已出场', CLEARED: '已清理' }[status] || status || '-'
}

function statusClass(status) {
  return { IN_YARD: 'in', OUT: 'out', CLEARED: 'clear' }[status] || ''
}

function pickStatus(idx) {
  statusIndex.value = idx
  reload()
}

async function load(append = false) {
  loading.value = true
  try {
    const params = { page: page.value, size: 10 }
    const status = statusValues[statusIndex.value]
    if (status) params.status = status
    const res = missing.value
      ? await listUnassignedDetains(params)
      : await listDetains({ ...params, parkingLotId: lotId.value })
    const rows = res.data?.list || []
    total.value = res.data?.total ?? 0
    list.value = append ? list.value.concat(rows) : rows
    failed.value = false
  } catch (_) {
    if (append) {
      page.value = Math.max(1, page.value - 1)
    } else {
      list.value = []
      total.value = 0
      failed.value = true
    }
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  return load(false)
}

async function loadMore() {
  if (loading.value || list.value.length >= total.value) return
  page.value += 1
  await load(true)
}

function goDetail(id) {
  uni.navigateTo({ url: `/pages/detain/detail?id=${id}` })
}
</script>

<style scoped>
.counts {
  margin-bottom: 16rpx;
  color: #333;
}
.status-row {
  display: flex;
  gap: 12rpx;
  margin-bottom: 20rpx;
}
.status-chip {
  flex: 1;
  text-align: center;
  background: #fff;
  border-radius: 12rpx;
  padding: 14rpx 0;
  font-size: 26rpx;
  color: #666;
}
.status-chip.on {
  background: #2979ff;
  color: #fff;
}
.plate {
  font-weight: 600;
  font-size: 34rpx;
}
.pill {
  font-size: 22rpx;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: #f0f0f0;
  color: #666;
}
.pill.in { color: #2979ff; background: #e8f1ff; }
.pill.out { color: #1f8a4c; background: #e7f6ee; }
.pill.clear { color: #888; background: #f2f3f5; }
.sub {
  margin-top: 8rpx;
  font-size: 26rpx;
  color: #444;
}
.meta {
  margin-top: 10rpx;
}
.center {
  text-align: center;
  padding: 80rpx 0;
}
.load-tip {
  text-align: center;
  padding: 24rpx 0 80rpx;
}
</style>
