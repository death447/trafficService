<template>
  <view class="page" :class="{ 'page-lock': lockHome }">
    <TaskList v-if="workspace === 'rescuer'" ref="taskRef" />
    <DetainHome v-if="workspace === 'parking'" ref="detainRef" />
    <PoliceTaskList v-if="workspace === 'police'" ref="policeRef" />
  </view>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { onHide, onReachBottom, onShow, onUnload } from '@dcloudio/uni-app'
import { getUserState } from '../../stores/user'
import { applyWorkbenchTabText, requirePageAccess } from '../../utils/guard.js'
import { startLocationReporter, stopLocationReporter } from '../../utils/locationReporter'
import TaskList from '../../components/TaskList.vue'
import DetainHome from '../../components/DetainHome.vue'
import PoliceTaskList from '../../components/PoliceTaskList.vue'

const workspace = ref('')
const taskRef = ref(null)
const detainRef = ref(null)
const policeRef = ref(null)
const lockHome = computed(() => workspace.value === 'parking')
let homeLocked = false

function preventHomeScroll(event) {
  event.preventDefault()
}

function applyHomeLock(lock) {
  if (typeof document === 'undefined') return
  if (lock === homeLocked) {
    if (lock) window.scrollTo(0, 0)
    return
  }
  homeLocked = lock
  const value = lock ? 'hidden' : ''
  const bounce = lock ? 'none' : ''
  document.documentElement.style.overflow = value
  document.body.style.overflow = value
  document.documentElement.style.overscrollBehavior = bounce
  document.body.style.overscrollBehavior = bounce
  document.body.style.position = lock ? 'fixed' : ''
  document.body.style.width = lock ? '100%' : ''
  document.body.style.left = lock ? '0' : ''
  document.body.style.top = lock ? '0' : ''
  if (lock) {
    window.scrollTo(0, 0)
    document.addEventListener('touchmove', preventHomeScroll, { passive: false })
  } else {
    document.removeEventListener('touchmove', preventHomeScroll)
  }
}

watch(lockHome, (lock) => applyHomeLock(lock))

onShow(() => {
  if (!requirePageAccess('shared')) return
  const state = getUserState()
  workspace.value = state.workspace
  applyHomeLock(state.workspace === 'parking')
  applyWorkbenchTabText(state.workspace)
  if (state.workspace === 'rescuer') startLocationReporter()
  if (state.workspace !== 'rescuer') stopLocationReporter()
  if (state.workspace === 'parking') {
    uni.hideTabBar({ animation: false })
  } else {
    uni.showTabBar({ animation: false })
  }
  nextTick(() => {
    taskRef.value?.reload()
    detainRef.value?.reload()
    policeRef.value?.reload()
  })
})

onHide(() => {
  applyHomeLock(false)
})

onUnload(() => {
  applyHomeLock(false)
})

onReachBottom(() => {
  if (workspace.value === 'police') policeRef.value?.loadMore?.()
})
</script>

<style scoped>
.page-lock {
  height: calc(100vh - var(--window-top, 44px));
  min-height: calc(100vh - var(--window-top, 44px));
  overflow: hidden;
  padding-bottom: 24rpx;
}
</style>
