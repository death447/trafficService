<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1>字典管理</h1>
        <p class="subtitle">入库下拉来自本系统字典：部门、施救方式、类型、颜色、厂牌。</p>
      </div>
    </div>

    <div class="panel tabs">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        type="button"
        :class="['tab-btn', { active: activeKey === tab.key }]"
        @click="activeKey = tab.key"
      >
        {{ tab.label }}
      </button>
    </div>

    <p v-if="error" class="error">{{ error }}</p>
    <p v-if="loading" class="loading-text">加载中…</p>
    <div v-else class="panel">
      <table class="data-table">
        <thead>
          <tr>
            <th v-if="activeKey === 'brands'">字母</th>
            <th>名称</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(row, index) in rows" :key="`${activeKey}-${index}-${row.name}`">
            <td v-if="activeKey === 'brands'">{{ row.remark || '—' }}</td>
            <td>{{ row.name }}</td>
          </tr>
          <tr v-if="!rows.length">
            <td :colspan="activeKey === 'brands' ? 2 : 1" class="empty-cell">暂无选项</td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { listLegacyDetainOptions } from '../../api/dict'

const tabs = [
  { key: 'depts', label: '扣押部门' },
  { key: 'methods', label: '施救方式' },
  { key: 'types', label: '车辆类型' },
  { key: 'colors', label: '车辆颜色' },
  { key: 'brands', label: '厂牌' }
]

const activeKey = ref('depts')
const options = ref(null)
const loading = ref(false)
const error = ref('')

const rows = computed(() => {
  const data = options.value || {}
  if (activeKey.value === 'brands') return data.brands || []
  return (data[activeKey.value] || []).map((name) => ({ name }))
})

async function loadOptions() {
  loading.value = true
  error.value = ''
  try {
    const res = await listLegacyDetainOptions()
    options.value = res.data || {}
  } catch (e) {
    error.value = e.response?.data?.message || e.message || '加载选项失败'
    options.value = {}
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadOptions()
})
</script>

<style scoped>
.tabs {
  display: flex;
  gap: 0.5rem;
  padding: 0.6rem;
  margin-bottom: 1rem;
}

.tab-btn {
  background: transparent;
  border: 1px solid var(--border-strong);
  color: var(--text-secondary);
  padding: 0.45rem 1rem;
  border-radius: var(--radius);
  cursor: pointer;
  font-size: 0.875rem;
}

.tab-btn.active {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
}

.empty-cell {
  text-align: center;
  color: var(--text-secondary);
  padding: 1.25rem 0.75rem;
}
</style>
