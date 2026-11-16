<template>
  <view class="bind-page">
    <view class="title">绑定系统账号</view>
    <view class="desc muted">首次使用需绑定本系统账号</view>
    <view class="card form">
      <view class="field">
        <view class="field-label">用户名</view>
        <input class="field-input" v-model="username" placeholder="请输入用户名" />
      </view>
      <view class="field">
        <view class="field-label">密码</view>
        <input class="field-input" v-model="password" password placeholder="请输入密码" />
      </view>
      <view class="btn-primary" :class="{ 'btn-disabled': loading }" @click="onBind">
        {{ loading ? '绑定中…' : '绑定并登录' }}
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { dingtalkBind } from '../../api/dingtalk'
import { setSession, getUserState } from '../../stores/user'
import { requirePageAccess } from '../../utils/guard.js'
import { startLocationReporter } from '../../utils/locationReporter'
import { resolveLoginTarget, shouldStartGps } from '../../utils/workspace.js'
import { ensureDingTalkReady } from '../../utils/dingtalk/jsapi.js'
import { requestDingTalkAuthCode } from '../../utils/dingtalk/auth.js'

const username = ref('')
const password = ref('')
const loading = ref(false)

onShow(() => {
  if (!requirePageAccess('public')) return
  if (getUserState().token) return
})

function applyLoginSuccess(data) {
  const permissions = data.permissions || []
  const target = resolveLoginTarget(permissions)
  if (target === 'none') {
    uni.showToast({ title: '无移动端权限', icon: 'none' })
    return
  }
  setSession({ ...data, workspace: target === 'select' ? '' : target })
  if (target === 'select') {
    uni.reLaunch({ url: '/pages/workspace/select' })
    return
  }
  if (shouldStartGps(target)) startLocationReporter()
  uni.switchTab({ url: '/pages/workbench/index' })
}

async function onBind() {
  if (loading.value) return
  if (!username.value || !password.value) {
    uni.showToast({ title: '请输入用户名和密码', icon: 'none' })
    return
  }
  loading.value = true
  try {
    await ensureDingTalkReady()
    const authCode = await requestDingTalkAuthCode()
    const res = await dingtalkBind({
      authCode,
      username: username.value,
      password: password.value
    })
    applyLoginSuccess(res.data || {})
  } catch (e) {
    uni.showToast({ title: (e && e.message) || '绑定失败', icon: 'none' })
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.bind-page {
  min-height: 100vh;
  padding: 48rpx 40rpx 40rpx;
  background: linear-gradient(180deg, #e8f0ff 0%, #f5f6f8 45%);
  box-sizing: border-box;
}
.title {
  font-size: 40rpx;
  font-weight: 700;
  color: #1a1a1a;
}
.desc {
  margin-top: 12rpx;
  margin-bottom: 36rpx;
  font-size: 26rpx;
  line-height: 1.5;
}
.form {
  padding: 36rpx 28rpx;
}
</style>
