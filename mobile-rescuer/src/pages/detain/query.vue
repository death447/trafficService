<template>
  <view class="page">
    <DetainList ref="listRef" :mode="mode" />
  </view>
</template>

<script setup>
import { nextTick, ref } from 'vue'
import { onLoad, onReachBottom, onShow } from '@dcloudio/uni-app'
import DetainList from '../../components/DetainList.vue'
import { requirePageAccess } from '../../utils/guard.js'

const mode = ref('query')
const ready = ref(false)
const listRef = ref(null)

onLoad((query) => {
  mode.value = query.mode === 'exit' || query.mode === 'clear' ? query.mode : 'query'
  const titles = { exit: '车辆出场', clear: '车辆清理', query: '车辆查询' }
  uni.setNavigationBarTitle({ title: titles[mode.value] })
  ready.value = true
  nextTick(() => listRef.value?.reload())
})

onShow(() => {
  if (!requirePageAccess('parking')) return
  if (!ready.value) return
  listRef.value?.reload()
})

onReachBottom(() => {
  listRef.value?.loadMore?.()
})
</script>
