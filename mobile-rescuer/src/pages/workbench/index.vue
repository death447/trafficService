<template>
  <view class="page">
    <TaskList v-if="workspace === 'rescuer'" ref="taskRef" />
    <DetainHome v-if="workspace === 'parking'" ref="detainRef" />
    <PoliceTaskList v-if="workspace === 'police'" ref="policeRef" />
  </view>
</template>

<script setup>
import { nextTick, ref } from 'vue'
import { onReachBottom, onShow } from '@dcloudio/uni-app'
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

onShow(() => {
  if (!requirePageAccess('shared')) return
  const state = getUserState()
  workspace.value = state.workspace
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

onReachBottom(() => {
  if (workspace.value === 'police') policeRef.value?.loadMore?.()
})
</script>
