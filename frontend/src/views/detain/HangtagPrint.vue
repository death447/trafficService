<template>
  <div class="hangtag-page">
    <div class="toolbar no-print">
      <button type="button" class="secondary" @click="goBack">返回</button>
      <button type="button" :disabled="!vehicle || loading" @click="onPrint">打印</button>
    </div>

    <p v-if="error" class="error">{{ error }}</p>
    <p v-if="loading" class="loading-text">加载中…</p>
    <div v-else-if="vehicle" class="hangtag-copies">
      <div
        v-for="item in printSheets"
        :key="item.key"
        class="hangtag-copy"
        :class="{ extra: item.copy > 1 }"
      >
        <HangtagFace :record="item.row" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getDetain, getHangtag } from '../../api/detain'
import { useUserStore } from '../../stores/user'
import HangtagFace from '../../components/HangtagFace.vue'
import { expandHangtagCopies } from '../../utils/hangtagCopies'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const vehicle = ref(null)
const loading = ref(false)
const error = ref('')
const printSheets = computed(() => expandHangtagCopies(vehicle.value ? [vehicle.value] : []))

async function loadDetail() {
  loading.value = true
  error.value = ''
  try {
    const res = store.hasPermission('hangtag:manage')
      ? await getHangtag(route.params.id)
      : await getDetain(route.params.id)
    vehicle.value = res.data || null
    if (!vehicle.value) {
      error.value = '扣留车辆不存在'
    }
  } catch (e) {
    error.value = e.response?.data?.message || e.message || '加载吊牌失败'
  } finally {
    loading.value = false
  }
}

function onPrint() {
  window.print()
}

function goBack() {
  router.push(store.hasPermission('hangtag:manage') ? '/detained-vehicles/hangtags' : '/detained-vehicles')
}

onMounted(() => {
  loadDetail()
})
</script>

<style scoped>
.hangtag-page {
  min-height: 100vh;
  padding: 1.5rem;
  background: #f4f7fa;
}

.toolbar {
  display: flex;
  gap: 0.6rem;
  margin-bottom: 1.25rem;
}

.hangtag-page :deep(.hangtag-face) {
  margin: 0 auto;
}

.hangtag-copy.extra {
  display: none;
}

@media print {
  .hangtag-page {
    padding: 0;
    background: #fff;
    min-height: auto;
  }

  .no-print {
    display: none !important;
  }

  .hangtag-copy,
  .hangtag-copy.extra {
    display: block;
    break-after: page;
    page-break-after: always;
  }

  .hangtag-copy:last-child {
    break-after: auto;
    page-break-after: auto;
  }

  .hangtag-page :deep(.hangtag-face) {
    margin: 0;
    border-color: #bbb;
  }
}
</style>

<style>
@page {
  size: 50mm 70mm;
  margin: 0;
}
</style>
