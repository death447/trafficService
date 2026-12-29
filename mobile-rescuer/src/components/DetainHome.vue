<template>
  <view>
    <view class="top">
      <text class="lead">请选择功能</text>
      <text class="mine" @click="goMine">我的</text>
    </view>
    <view class="grid">
      <view class="tile" v-for="item in modules" :key="item.title" @click="open(item)">
        <view class="tile-title">{{ item.title }}</view>
        <view class="tile-desc">{{ item.desc }}</view>
      </view>
    </view>
    <view v-if="!modules.length" class="muted center">当前账号没有扣车功能</view>
  </view>
</template>

<script setup>
import { computed, ref } from 'vue'
import { getUserState } from '../stores/user'

const permissions = ref([])

const modules = computed(() => {
  const has = (code) => permissions.value.includes(code)
  const items = []
  if (has('detain:add')) {
    items.push({ title: '车辆录入', desc: '登记扣押车辆', url: '/pages/detain/checkin' })
  }
  if (has('detain:out')) {
    items.push({ title: '车辆出场', desc: '办理出库', url: '/pages/detain/query?mode=exit' })
  }
  if (has('detain:clear')) {
    items.push({ title: '车辆清理', desc: '办理清理', url: '/pages/detain/query?mode=clear' })
  }
  if (has('detain:query')) {
    items.push({ title: '车辆查询', desc: '按编号或车牌查找', url: '/pages/detain/query?mode=query' })
    items.push({ title: '车辆统计', desc: '车型与扣押部门', url: '/pages/detain/stats' })
    items.push({ title: '车辆车场', desc: '按停车场查看', url: '/pages/detain/yards' })
  }
  return items
})

function reload() {
  permissions.value = getUserState().permissions || []
}

function open(item) {
  uni.navigateTo({ url: item.url })
}

function goMine() {
  uni.switchTab({ url: '/pages/mine/index' })
}

defineExpose({ reload })

reload()
</script>

<style scoped>
.top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin: 8rpx 8rpx 20rpx;
}
.lead {
  color: #666;
  font-size: 26rpx;
}
.mine {
  color: #2979ff;
  font-size: 28rpx;
}
.grid {
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
}
.tile {
  width: calc(50% - 8rpx);
  box-sizing: border-box;
  background: #fff;
  border-radius: 16rpx;
  padding: 36rpx 28rpx;
  min-height: 168rpx;
}
.tile-title {
  font-size: 32rpx;
  font-weight: 600;
}
.tile-desc {
  margin-top: 10rpx;
  color: #888;
  font-size: 24rpx;
  line-height: 1.4;
}
.center {
  text-align: center;
  padding: 80rpx 0;
}
</style>
