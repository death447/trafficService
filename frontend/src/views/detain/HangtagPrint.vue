<template>
  <div class="hangtag-page">
    <div class="toolbar no-print">
      <button type="button" class="secondary" @click="goBack">返回</button>
      <button type="button" :disabled="!vehicle || loading" @click="onPrint">打印</button>
    </div>

    <p v-if="error" class="error">{{ error }}</p>
    <p v-if="loading" class="loading-text">加载中…</p>
    <HangtagFace v-else-if="vehicle" :record="vehicle" />
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getDetain, getHangtag } from '../../api/detain'
import { useUserStore } from '../../stores/user'
import HangtagFace from '../../components/HangtagFace.vue'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const vehicle = ref(null)
const loading = ref(false)
const error = ref('')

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

@media print {
  .hangtag-page {
    padding: 0;
    background: #fff;
    min-height: auto;
  }

  .no-print {
    display: none !important;
  }

  .hangtag-page :deep(.hangtag-face) {
    margin: 0;
    border-color: #bbb;
  }
}
</style>
