<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1>车型管理</h1>
        <p class="subtitle">与入库车辆类型同一份，来自本系统字典。派单时选择的也是这份。</p>
      </div>
    </div>

    <p v-if="error" class="error">{{ error }}</p>
    <p v-if="loading" class="loading-text">加载中…</p>
    <div v-else class="panel">
      <table class="data-table">
        <thead>
          <tr>
            <th>名称</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(name, index) in types" :key="`${index}-${name}`">
            <td>{{ name }}</td>
          </tr>
          <tr v-if="!types.length">
            <td class="empty-cell">暂无车型</td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { listLegacyDetainOptions } from '../../api/dict'

const types = ref([])
const loading = ref(false)
const error = ref('')

async function loadTypes() {
  loading.value = true
  error.value = ''
  try {
    const res = await listLegacyDetainOptions()
    types.value = res.data?.types || []
  } catch (e) {
    error.value = e.response?.data?.message || e.message || '加载车型失败'
    types.value = []
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadTypes()
})
</script>

<style scoped>
.empty-cell {
  text-align: center;
  color: var(--text-secondary);
  padding: 1.25rem 0.75rem;
}
</style>
