<template>
  <view class="page">
    <view class="card profile">
      <view class="name">{{ profile.realName || profile.username || '-' }}</view>
      <view class="muted">@{{ profile.username || '-' }}</view>
      <view class="line">手机：{{ profile.phone || '未填写' }}</view>
      <view class="line">邮箱：{{ profile.email || '未填写' }}</view>
    </view>

    <view class="card" v-if="workspace === 'rescuer'">
      <view class="section-title">绑定车辆</view>
      <view v-if="vehicle">
        <view class="line">车牌：{{ vehicle.plateNo || '-' }}</view>
        <view class="line muted">车辆 ID：{{ vehicle.id }}</view>
      </view>
      <view v-else class="muted">尚未绑定施救车辆</view>
    </view>

    <view class="card" v-if="dingtalkBound">
      <view class="section-title">钉钉</view>
      <view class="line">已绑定钉钉</view>
      <view class="btn-ghost" style="margin-top: 20rpx" @click="onUnbindDingtalk">解除钉钉绑定</view>
    </view>

    <view v-if="workspace === 'parking'" class="btn-ghost" @click="goHome">返回功能首页</view>
    <view class="btn-ghost" :style="workspace === 'parking' ? 'margin-top: 20rpx' : ''" @click="goEdit">编辑资料</view>
    <view v-if="workspace === 'rescuer'" class="btn-ghost" style="margin-top: 20rpx" @click="goBind">扫码/手输绑车</view>
    <view class="btn-danger" style="margin-top: 20rpx" @click="onLogout">退出登录</view>
  </view>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { getMe } from '../../api/auth'
import { dingtalkUnbind } from '../../api/dingtalk'
import { getBoundVehicle } from '../../api/rescuer'
import { getUserState, logout } from '../../stores/user'
import { requirePageAccess } from '../../utils/guard.js'
import { startLocationReporter } from '../../utils/locationReporter'

const profile = reactive({
  username: '',
  realName: '',
  phone: '',
  email: ''
})
const vehicle = ref(null)
const workspace = ref('')
const dingtalkBound = ref(false)

onShow(() => {
  if (!requirePageAccess('shared')) return
  workspace.value = getUserState().workspace
  if (workspace.value === 'parking') {
    uni.hideTabBar({ animation: false })
  } else {
    uni.showTabBar({ animation: false })
  }
  startLocationReporter()
  load()
})

async function load() {
  try {
    if (workspace.value === 'rescuer') {
      const [p, v] = await Promise.all([getMe(), getBoundVehicle()])
      Object.assign(profile, p.data || {})
      dingtalkBound.value = !!(p.data && p.data.dingtalkBound)
      vehicle.value = v.data || null
    } else {
      const p = await getMe()
      Object.assign(profile, p.data || {})
      dingtalkBound.value = !!(p.data && p.data.dingtalkBound)
      vehicle.value = null
    }
  } catch (_) {}
}

function goHome() {
  uni.switchTab({ url: '/pages/workbench/index' })
}

function goEdit() {
  uni.navigateTo({ url: '/pages/mine/edit' })
}

function goBind() {
  uni.navigateTo({ url: '/pages/mine/bind' })
}

function onUnbindDingtalk() {
  uni.showModal({
    title: '确认解除钉钉绑定？',
    content: '解绑后下次在钉钉内打开需重新绑定，不会退出登录。',
    success: async (r) => {
      if (!r.confirm) return
      try {
        await dingtalkUnbind()
        uni.showToast({ title: '已解除钉钉绑定', icon: 'success' })
        await load()
      } catch (e) {
        uni.showToast({ title: (e && e.message) || '解绑失败', icon: 'none' })
      }
    }
  })
}

function onLogout() {
  uni.showModal({
    title: '确认退出？',
    success: (r) => {
      if (r.confirm) logout()
    }
  })
}
</script>

<style scoped>
.profile .name {
  font-size: 36rpx;
  font-weight: 700;
}
.line {
  margin-top: 12rpx;
}
.section-title {
  font-weight: 600;
  margin-bottom: 12rpx;
}
</style>
