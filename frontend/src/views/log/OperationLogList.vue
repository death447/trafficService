<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1>操作日志</h1>
        <p class="subtitle">记录写操作的操作人、入参与响应，可按模块、工单号、操作人追溯</p>
      </div>
    </div>

    <div class="panel filters">
      <label>
        模块
        <select v-model="filters.module">
          <option value="">全部</option>
          <option v-for="item in modules" :key="item" :value="item">{{ item }}</option>
        </select>
      </label>
      <label>
        操作
        <input v-model.trim="filters.action" placeholder="如：派单" />
      </label>
      <label>
        工单号 / 业务号
        <input v-model.trim="filters.bizNo" placeholder="如：RO202610280002" />
      </label>
      <label>
        操作人
        <input v-model.trim="filters.operator" placeholder="账号或姓名" />
      </label>
      <label>
        结果
        <select v-model="filters.status">
          <option value="">全部</option>
          <option value="1">成功</option>
          <option value="0">失败</option>
        </select>
      </label>
      <label>
        开始时间
        <input v-model="filters.from" type="datetime-local" />
      </label>
      <label>
        结束时间
        <input v-model="filters.to" type="datetime-local" />
      </label>
      <div class="filter-actions">
        <button type="button" @click="onQuery">查询</button>
        <button type="button" class="secondary" @click="resetFilters">重置</button>
      </div>
    </div>

    <p v-if="error" class="error">{{ error }}</p>
    <p v-if="loading" class="loading-text">加载中…</p>
    <div v-else class="panel">
      <table class="data-table">
        <thead>
          <tr>
            <th>时间</th>
            <th>模块</th>
            <th>操作</th>
            <th>工单号 / 业务号</th>
            <th>操作人</th>
            <th>来源</th>
            <th>结果</th>
            <th>耗时</th>
            <th>IP</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in items" :key="row.id">
            <td class="nowrap">{{ formatDateTime(row.createTime) }}</td>
            <td>{{ row.module }}</td>
            <td>{{ row.action }}</td>
            <td class="nowrap">{{ row.bizNo || (row.bizId ? `#${row.bizId}` : '—') }}</td>
            <td>{{ operatorLabel(row) }}</td>
            <td>{{ row.operatorType === 'MOBILE' ? '移动端' : 'PC' }}</td>
            <td>
              <span :class="['badge', row.status === 1 ? 'badge-success' : 'badge-fail']">
                {{ row.status === 1 ? '成功' : '失败' }}
              </span>
            </td>
            <td class="nowrap">{{ row.costMs ?? '—' }} ms</td>
            <td class="nowrap">{{ row.clientIp || '—' }}</td>
            <td class="actions">
              <button type="button" @click="openDetail(row)">详情</button>
            </td>
          </tr>
          <tr v-if="!items.length">
            <td colspan="10" class="empty-cell">暂无操作日志</td>
          </tr>
        </tbody>
      </table>
    </div>
    <PaginationBar
      v-if="!loading"
      :page="pagination.page"
      :size="pagination.size"
      :total="pagination.total"
      @update:page="onPageChange"
      @update:size="onSizeChange"
    />

    <div v-if="detailVisible" class="modal" @click.self="closeDetail">
      <div class="modal-card detail-card">
        <h2>日志详情</h2>
        <p v-if="detailLoading" class="loading-text">加载中…</p>
        <p v-if="detailError" class="error">{{ detailError }}</p>
        <template v-if="detail && !detailLoading">
          <div class="detail-grid">
            <div><span>时间</span>{{ formatDateTime(detail.createTime) }}</div>
            <div><span>模块 / 操作</span>{{ detail.module }} / {{ detail.action }}</div>
            <div><span>操作人</span>{{ operatorLabel(detail) }}</div>
            <div><span>来源</span>{{ detail.operatorType === 'MOBILE' ? '移动端' : 'PC' }}</div>
            <div><span>结果</span>{{ detail.status === 1 ? '成功' : '失败' }}</div>
            <div><span>耗时</span>{{ detail.costMs ?? '—' }} ms</div>
            <div><span>请求</span>{{ detail.requestMethod }} {{ detail.requestUrl }}</div>
            <div><span>处理方法</span>{{ detail.classMethod || '—' }}</div>
            <div><span>客户端 IP</span>{{ detail.clientIp || '—' }}</div>
            <div><span>业务单号</span>{{ detail.bizNo || (detail.bizId ? `#${detail.bizId}` : '—') }}</div>
          </div>
          <p v-if="detail.errorMsg" class="detail-error">失败原因：{{ detail.errorMsg }}</p>
          <div class="payload-block">
            <h3>入参</h3>
            <pre>{{ pretty(detail.requestParams) }}</pre>
          </div>
          <div class="payload-block">
            <h3>响应</h3>
            <pre>{{ pretty(detail.responseBody) }}</pre>
          </div>
        </template>
        <div class="modal-actions">
          <button type="button" class="secondary" @click="closeDetail">关闭</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { getLog, getLogOptions, listLogs } from '../../api/operationLog'
import PaginationBar from '../../components/PaginationBar.vue'

const items = ref([])
const modules = ref([])
const pagination = reactive({ page: 1, size: 10, total: 0 })
const loading = ref(false)
const error = ref('')

const filters = reactive({
  module: '',
  action: '',
  bizNo: '',
  operator: '',
  status: '',
  from: '',
  to: ''
})

const detailVisible = ref(false)
const detailLoading = ref(false)
const detailError = ref('')
const detail = ref(null)

function formatDateTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 19)
}

function operatorLabel(row) {
  if (!row) return '—'
  const name = row.operatorRealName
  const account = row.operatorName
  if (name && account) return `${name}（${account}）`
  return name || account || '—'
}

function toApiDateTime(value) {
  if (!value) return undefined
  const text = String(value).replace('T', ' ')
  return text.length === 16 ? `${text}:00` : text.slice(0, 19)
}

function pretty(value) {
  if (!value) return '—'
  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch (e) {
    return value
  }
}

async function loadOptions() {
  try {
    const res = await getLogOptions()
    modules.value = res.data?.modules || []
  } catch (e) {
    modules.value = []
  }
}

async function loadList() {
  loading.value = true
  error.value = ''
  try {
    const params = { page: pagination.page, size: pagination.size }
    if (filters.module) params.module = filters.module
    if (filters.action) params.action = filters.action
    if (filters.bizNo) params.bizNo = filters.bizNo
    if (filters.operator) params.operator = filters.operator
    if (filters.status !== '') params.status = Number(filters.status)
    const from = toApiDateTime(filters.from)
    const to = toApiDateTime(filters.to)
    if (from) params.from = from
    if (to) params.to = to

    const res = await listLogs(params)
    items.value = res.data?.list || []
    pagination.total = res.data?.total ?? 0
    if (res.data?.page) pagination.page = res.data.page
    if (res.data?.size) pagination.size = res.data.size
  } catch (e) {
    error.value = e.response?.data?.message || e.message || '加载操作日志失败'
    items.value = []
    pagination.total = 0
  } finally {
    loading.value = false
  }
}

function onQuery() {
  pagination.page = 1
  loadList()
}

function resetFilters() {
  filters.module = ''
  filters.action = ''
  filters.bizNo = ''
  filters.operator = ''
  filters.status = ''
  filters.from = ''
  filters.to = ''
  pagination.page = 1
  loadList()
}

function onPageChange(page) {
  pagination.page = page
  loadList()
}

function onSizeChange(size) {
  pagination.size = size
  pagination.page = 1
  loadList()
}

async function openDetail(row) {
  detailVisible.value = true
  detailLoading.value = true
  detailError.value = ''
  detail.value = null
  try {
    const res = await getLog(row.id)
    detail.value = res.data || null
  } catch (e) {
    detailError.value = e.response?.data?.message || e.message || '加载日志详情失败'
  } finally {
    detailLoading.value = false
  }
}

function closeDetail() {
  detailVisible.value = false
  detail.value = null
  detailError.value = ''
}

onMounted(() => {
  loadOptions()
  loadList()
})
</script>

<style scoped>
.filters {
  display: flex;
  flex-wrap: wrap;
  gap: 0.85rem 1rem;
  align-items: flex-end;
  padding: 0.9rem 1rem;
  margin-bottom: 1rem;
}

.filters label {
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
  font-size: 0.8rem;
  color: var(--text-secondary);
  min-width: 150px;
}

.filters input,
.filters select {
  padding: 0.45rem 0.6rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius);
  font-size: 0.875rem;
  color: var(--text);
  background: #fff;
}

.filter-actions {
  display: flex;
  gap: 0.5rem;
  padding-bottom: 0.05rem;
}

.nowrap {
  white-space: nowrap;
}

.empty-cell {
  text-align: center;
  color: var(--text-secondary);
  padding: 1.25rem 0.75rem;
}

.badge-fail {
  background: rgba(201, 68, 68, 0.12);
  color: var(--danger);
}

.detail-card {
  width: min(880px, 92vw);
  max-height: 88vh;
  overflow-y: auto;
}

.detail-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 0.6rem 1.2rem;
  margin-bottom: 1rem;
  font-size: 0.875rem;
}

.detail-grid div {
  color: var(--text);
  word-break: break-all;
}

.detail-grid span {
  display: block;
  color: var(--text-secondary);
  font-size: 0.78rem;
  margin-bottom: 0.15rem;
}

.detail-error {
  color: var(--danger);
  font-size: 0.875rem;
  margin-bottom: 0.85rem;
}

.payload-block {
  margin-bottom: 1rem;
}

.payload-block h3 {
  font-size: 0.85rem;
  color: var(--text-secondary);
  margin-bottom: 0.35rem;
}

.payload-block pre {
  margin: 0;
  padding: 0.75rem;
  background: var(--bg-muted);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  font-size: 0.78rem;
  line-height: 1.5;
  max-height: 260px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
