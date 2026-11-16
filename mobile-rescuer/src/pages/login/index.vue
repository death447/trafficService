<template>
  <view class="login-page">
    <view class="brand">救援移动端</view>
    <view class="sub">道路交通事故救援派单系统</view>

    <view v-if="ssoPending" class="card form">
      <view class="sso-status">钉钉登录中…</view>
      <view class="link" @click="usePasswordLogin">使用账号密码登录</view>
    </view>

    <view v-else class="card form">
      <view class="field">
        <view class="field-label">用户名</view>
        <input class="field-input" v-model="username" placeholder="请输入用户名" />
      </view>
      <view class="field">
        <view class="field-label">密码</view>
        <input class="field-input" v-model="password" password placeholder="请输入密码" />
      </view>
      <view class="btn-primary" :class="{ 'btn-disabled': loading }" @click="onLogin">
        {{ loading ? '登录中…' : '登录' }}
      </view>
      <view class="hint muted">towdriver / parkingadmin / trafficpolice / admin123</view>
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { loginApi } from '../../api/auth'
import { dingtalkLogin } from '../../api/dingtalk'
import { setSession, getUserState } from '../../stores/user'
import { requirePageAccess } from '../../utils/guard.js'
import { startLocationReporter } from '../../utils/locationReporter'
import { resolveLoginTarget, shouldStartGps } from '../../utils/workspace.js'
import { isDingTalk } from '../../utils/dingtalk/env.js'
import { ensureDingTalkReady } from '../../utils/dingtalk/jsapi.js'
import { requestDingTalkAuthCode } from '../../utils/dingtalk/auth.js'

const username = ref('towdriver')
const password = ref('admin123')
const loading = ref(false)
const ssoPending = ref(false)
const ssoCancelled = ref(false)
let ssoStarted = false

onShow(() => {
  if (!requirePageAccess('public')) return
  if (getUserState().token) return
  if (!isDingTalk() || ssoCancelled.value || ssoStarted) return
  ssoStarted = true
  runDingTalkSso()
})

function usePasswordLogin() {
  ssoCancelled.value = true
  ssoPending.value = false
}

function applyLoginSuccess(data) {
  const permissions = data.permissions || []
  const target = resolveLoginTarget(permissions)
  if (target === 'none') {
    uni.showToast({ title: '无移动端权限', icon: 'none' })
    return false
  }
  setSession({ ...data, workspace: target === 'select' ? '' : target })
  if (target === 'select') {
    uni.reLaunch({ url: '/pages/workspace/select' })
    return true
  }
  if (shouldStartGps(target)) startLocationReporter()
  uni.switchTab({ url: '/pages/workbench/index' })
  return true
}

async function runDingTalkSso() {
  ssoPending.value = true
  try {
    await ensureDingTalkReady()
    if (ssoCancelled.value) return
    const authCode = await requestDingTalkAuthCode()
    if (ssoCancelled.value) return
    const res = await dingtalkLogin(authCode)
    if (ssoCancelled.value) return
    if (!applyLoginSuccess(res.data || {})) {
      ssoCancelled.value = true
      ssoPending.value = false
    }
  } catch (e) {
    if (ssoCancelled.value) return
    if (e && e.code === 40401) {
      uni.reLaunch({ url: '/pages/login/bind' })
      return
    }
    ssoPending.value = false
    uni.showToast({ title: (e && e.message) || '钉钉登录失败', icon: 'none' })
  }
}

async function onLogin() {
  if (loading.value) return
  if (!username.value || !password.value) {
    uni.showToast({ title: '请输入用户名和密码', icon: 'none' })
    return
  }
  loading.value = true
  try {
    const res = await loginApi({ username: username.value, password: password.value })
    applyLoginSuccess(res.data || {})
  } catch (e) {
    uni.showToast({ title: e.message || '登录失败', icon: 'none' })
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  padding: 120rpx 40rpx 40rpx;
  background: linear-gradient(180deg, #e8f0ff 0%, #f5f6f8 45%);
  box-sizing: border-box;
}
.brand {
  font-size: 48rpx;
  font-weight: 700;
  color: #1a1a1a;
}
.sub {
  margin-top: 12rpx;
  margin-bottom: 48rpx;
  color: #666;
  font-size: 26rpx;
}
.form {
  padding: 36rpx 28rpx;
}
.hint {
  margin-top: 28rpx;
  text-align: center;
}
.sso-status {
  text-align: center;
  font-size: 30rpx;
  color: #333;
  padding: 24rpx 0 12rpx;
}
.link {
  margin-top: 28rpx;
  text-align: center;
  color: #2f6bff;
  font-size: 28rpx;
}
</style>
