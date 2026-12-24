<template>
  <view class="page">
    <view v-if="loading" class="muted center">加载中…</view>
    <view v-else-if="failed" class="muted center">加载失败</view>
    <view v-else>
      <view class="summary">
        <view class="sum-item" :class="{ on: selected === '' }" @click="selectStatus('')">
          <view class="sum-num">{{ stats.total }}</view>
          <view class="sum-label">总车辆数</view>
        </view>
        <view class="sum-item" :class="{ on: selected === 'IN_YARD' }" @click="selectStatus('IN_YARD')">
          <view class="sum-num">{{ stats.inYard }}</view>
          <view class="sum-label">未出场</view>
        </view>
        <view class="sum-item" :class="{ on: selected === 'OUT' }" @click="selectStatus('OUT')">
          <view class="sum-num">{{ stats.out }}</view>
          <view class="sum-label">已出场</view>
        </view>
        <view class="sum-item" :class="{ on: selected === 'CLEARED' }" @click="selectStatus('CLEARED')">
          <view class="sum-num">{{ stats.cleared }}</view>
          <view class="sum-label">已清理</view>
        </view>
      </view>
      <scroll-view scroll-x class="table-wrap" :class="{ dim: tableLoading }">
        <view class="table">
          <view class="tr head">
            <text class="td type">车型</text>
            <text class="td" v-for="dept in stats.depts" :key="dept">{{ dept }}</text>
            <text class="td">合计</text>
          </view>
          <view class="tr" v-for="row in stats.rows" :key="row.type">
            <text class="td type">{{ row.type }}</text>
            <text class="td" v-for="(n, idx) in row.counts" :key="idx">{{ n }}</text>
            <text class="td">{{ row.total }}</text>
          </view>
          <view class="tr head">
            <text class="td type">合计</text>
            <text class="td" v-for="(n, idx) in stats.columnTotals" :key="idx">{{ n }}</text>
            <text class="td">{{ stats.grandTotal }}</text>
          </view>
        </view>
      </scroll-view>
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { detainStats } from '../../api/detain'
import { requirePageAccess } from '../../utils/guard.js'

const loading = ref(true)
const tableLoading = ref(false)
const failed = ref(false)
const selected = ref('')
let requestSeq = 0
const stats = ref({
  total: 0,
  inYard: 0,
  out: 0,
  cleared: 0,
  depts: [],
  rows: [],
  columnTotals: [],
  grandTotal: 0
})

onShow(() => {
  if (!requirePageAccess('parking')) return
  load()
})

function selectStatus(status) {
  if (selected.value === status) return
  selected.value = status
  load()
}

async function load() {
  const seq = ++requestSeq
  const first = stats.value.rows.length === 0 && stats.value.depts.length === 0
  if (first) loading.value = true
  else tableLoading.value = true
  failed.value = false
  try {
    const res = await detainStats(selected.value)
    if (seq !== requestSeq) return
    stats.value = res.data || stats.value
  } catch (_) {
    if (seq !== requestSeq) return
    if (first) failed.value = true
    else uni.showToast({ title: '统计加载失败', icon: 'none' })
  } finally {
    if (seq === requestSeq) {
      loading.value = false
      tableLoading.value = false
    }
  }
}
</script>

<style scoped>
.center {
  text-align: center;
  padding: 80rpx 0;
}
.summary {
  display: flex;
  background: #fff;
  border-radius: 16rpx;
  padding: 24rpx 8rpx;
  margin-bottom: 16rpx;
}
.sum-item {
  flex: 1;
  text-align: center;
  margin: 0 4rpx;
  padding: 8rpx 0;
  border-radius: 12rpx;
}
.sum-item.on {
  background: #2979ff;
}
.sum-num {
  font-size: 36rpx;
  font-weight: 600;
  color: #2979ff;
}
.sum-label {
  color: #999;
  font-size: 24rpx;
}
.sum-item.on .sum-num,
.sum-item.on .sum-label {
  color: #fff;
}
.table-wrap.dim {
  opacity: 0.55;
}
.table-wrap {
  width: 100%;
  background: #fff;
  border-radius: 16rpx;
}
.table {
  min-width: 100%;
}
.tr {
  display: flex;
  border-bottom: 1px solid #eee;
}
.tr.head {
  background: #f7f8fa;
  font-weight: 600;
}
.td {
  width: 140rpx;
  flex: none;
  padding: 18rpx 8rpx;
  text-align: center;
  font-size: 24rpx;
  color: #333;
  box-sizing: border-box;
}
.td.type {
  width: 180rpx;
  text-align: left;
  padding-left: 16rpx;
  position: sticky;
  left: 0;
  background: #fff;
  z-index: 1;
}
.tr.head .td.type {
  background: #f7f8fa;
}
</style>
