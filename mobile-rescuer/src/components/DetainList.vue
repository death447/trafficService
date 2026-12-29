<template>
  <view>
    <view v-if="!yardOnly" class="stat-bar">
      <view class="stat" :class="{ on: statusIndex === 0 }" @click="pickStatus(0)">
        <view class="stat-num">{{ totalCount }}</view>
        <view class="stat-label">全部</view>
      </view>
      <view class="stat" :class="{ on: statusIndex === 1 }" @click="pickStatus(1)">
        <view class="stat-num">{{ counts.IN_YARD }}</view>
        <view class="stat-label">未出场</view>
      </view>
      <view class="stat" :class="{ on: statusIndex === 2 }" @click="pickStatus(2)">
        <view class="stat-num">{{ counts.OUT }}</view>
        <view class="stat-label">已出场</view>
      </view>
      <view class="stat" :class="{ on: statusIndex === 3 }" @click="pickStatus(3)">
        <view class="stat-num">{{ counts.CLEARED }}</view>
        <view class="stat-label">已清理</view>
      </view>
    </view>

    <view v-if="mode === 'exit'" class="muted hint">未出场车辆，点进详情办理出库</view>
    <view v-else-if="mode === 'clear'" class="muted hint">未出场车辆，点进详情办理清理。出库后不能清理</view>

    <view class="card filters">
      <view class="search-bar">
        <input
          class="field-input search-input"
          v-model="keyword"
          placeholder="入场编号、车牌号或扣押编号"
          confirm-type="search"
          @confirm="onConfirmKeyword"
        />
        <view class="scan-btn" @click="goScan">扫码</view>
        <view class="query-btn" @click="onQuery">查询</view>
      </view>
    </view>

    <view v-if="loading && !list.length" class="muted center">加载中…</view>
    <view v-else-if="loadFailed && !list.length" class="muted center">加载失败</view>
    <view v-else-if="!list.length" class="muted center">暂无扣留车辆</view>
    <view v-else>
      <view class="card item" v-for="item in list" :key="item.id" @click="goDetail(item.id)">
        <view class="row-between">
          <text class="plate-title">{{ item.plateNo || '无牌' }}</text>
          <text class="pill" :class="statusClass(item.status)">{{ statusText(item.status) }}</text>
        </view>
        <view class="sub">{{ vehicleLine(item) }}</view>
        <view class="sub">{{ placeLine(item) }}</view>
        <view class="muted meta">入场 {{ item.entryNo || '-' }} · 扣押 {{ item.detainNo || '-' }}</view>
      </view>
      <view class="muted load-tip">
        {{ loading ? '加载中…' : (list.length >= total ? '没有更多了' : '上滑加载更多') }}
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { listDetains } from '../api/detain'
import { confirmInputValue, normalizeHangtagText } from '../utils/workspace.js'

const props = defineProps({
  mode: { type: String, default: 'query' }
})

const PAGE_SIZE = 10
const yardOnly = computed(() => props.mode === 'exit' || props.mode === 'clear')

const keyword = ref('')
const statusIndex = ref(0)

watch(() => props.mode, (value) => {
  if (value === 'exit' || value === 'clear') statusIndex.value = 1
}, { immediate: true })
const statusValues = ['', 'IN_YARD', 'OUT', 'CLEARED']
const counts = ref({ IN_YARD: 0, OUT: 0, CLEARED: 0 })
const totalCount = computed(() => Number(counts.value.IN_YARD || 0) + Number(counts.value.OUT || 0) + Number(counts.value.CLEARED || 0))
const page = ref(1)
const total = ref(0)
const list = ref([])
const loading = ref(true)
const loadFailed = ref(false)

function statusText(status) {
  return { IN_YARD: '未出场', OUT: '已出场', CLEARED: '已清理' }[status] || status || '-'
}

function statusClass(status) {
  return { IN_YARD: 'in', OUT: 'out', CLEARED: 'clear' }[status] || ''
}

function joinParts(parts) {
  return parts.filter(Boolean).join(' · ') || '-'
}

function vehicleLine(item) {
  return joinParts([item.vehicleType, item.vehicleColor, item.brandModel])
}

function placeLine(item) {
  const area = item.parkingAreaName || item.sourceArea
  const dept = item.detainDept && item.detainDept !== area ? item.detainDept : ''
  return joinParts([item.parkingLotName, area, dept])
}

function pickStatus(index) {
  statusIndex.value = index
  onQuery()
}

async function load(append = false) {
  loading.value = true
  try {
    const params = { page: page.value, size: PAGE_SIZE }
    const status = statusValues[statusIndex.value]
    if (status) params.status = status
    const word = normalizeHangtagText(keyword.value)
    if (word) params.keyword = word
    const res = await listDetains(params)
    const rows = res.data?.list || []
    total.value = res.data?.total ?? 0
    counts.value = res.data?.counts || { IN_YARD: 0, OUT: 0, CLEARED: 0 }
    list.value = append ? list.value.concat(rows) : rows
    loadFailed.value = false
  } catch (_) {
    if (append) {
      page.value = Math.max(1, page.value - 1)
      uni.showToast({ title: '加载失败', icon: 'none' })
    } else {
      list.value = []
      total.value = 0
      loadFailed.value = true
    }
  } finally {
    loading.value = false
  }
}

function reload() {
  if (yardOnly.value) statusIndex.value = 1
  page.value = 1
  return load(false)
}

async function loadMore() {
  if (loading.value || list.value.length >= total.value) return
  page.value += 1
  await load(true)
}

function onConfirmKeyword(e) {
  keyword.value = confirmInputValue(e, keyword.value)
  onQuery()
}

function onQuery() {
  reload()
}

function detailQuery(id) {
  const mode = yardOnly.value ? `&mode=${props.mode}` : ''
  return `/pages/detain/detail?id=${id}${mode}`
}

function goScan() {
  const mode = yardOnly.value ? `?mode=${props.mode}` : ''
  uni.navigateTo({ url: `/pages/detain/scan${mode}` })
}

function goDetail(id) {
  uni.navigateTo({ url: detailQuery(id) })
}

defineExpose({ reload, loadMore })

function onWindowScroll() {
  if (typeof document === 'undefined') return
  const doc = document.documentElement
  const remain = doc.scrollHeight - window.innerHeight - window.scrollY
  if (remain < 80) loadMore()
}

onMounted(() => {
  if (typeof window === 'undefined') return
  window.addEventListener('scroll', onWindowScroll, { passive: true })
})

onUnmounted(() => {
  if (typeof window === 'undefined') return
  window.removeEventListener('scroll', onWindowScroll)
})
</script>

<style scoped>
.stat-bar {
  display: flex;
  background: #fff;
  border-radius: 16rpx;
  margin-bottom: 16rpx;
  overflow: hidden;
}
.stat {
  flex: 1;
  text-align: center;
  padding: 18rpx 0;
}
.stat.on {
  background: #2979ff;
}
.stat-num {
  font-size: 34rpx;
  font-weight: 600;
  color: #222;
}
.stat-label {
  margin-top: 4rpx;
  font-size: 22rpx;
  color: #888;
}
.stat.on .stat-num,
.stat.on .stat-label {
  color: #fff;
}
.hint {
  display: block;
  margin: 0 8rpx 16rpx;
}
.search-bar {
  display: flex;
  align-items: stretch;
  gap: 12rpx;
}
.search-input {
  flex: 1;
  width: auto;
  min-width: 0;
  margin-bottom: 0;
}
.scan-btn,
.query-btn {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  min-width: 112rpx;
  padding: 0 22rpx;
  border-radius: 12rpx;
  font-size: 28rpx;
  white-space: nowrap;
  box-sizing: border-box;
}
.scan-btn {
  background: #fff;
  color: #2979ff;
  border: 1px solid #2979ff;
}
.query-btn {
  background: #2979ff;
  color: #fff;
}
.plate-title {
  font-size: 34rpx;
  font-weight: 600;
}
.pill {
  font-size: 22rpx;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: #f0f0f0;
  color: #666;
}
.pill.in {
  color: #2979ff;
  background: #e8f1ff;
}
.pill.out {
  color: #1f8a4c;
  background: #e7f6ee;
}
.pill.clear {
  color: #888;
  background: #f2f3f5;
}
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
