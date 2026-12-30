<template>
  <div class="page hangtag-board">
    <div class="page-header">
      <div>
        <h1>入库吊牌</h1>
        <p class="subtitle">按旧系统吊牌样式查看全部入库单，打印尺寸约 50mm × 70mm。</p>
        <p class="counts">共 {{ pagination.total }} 张</p>
        <p v-if="autoPrint" class="counts">自动打印已开启，每分钟检查未打印吊牌</p>
        <p v-if="autoPrint && printQueue.length" class="counts countdown">正在自动打印未打印吊牌</p>
        <p v-else-if="autoPrint" class="counts countdown">{{ formatPollCountdown(countdownSec) }}</p>
        <p v-if="pollHint" class="counts">{{ pollHint }}</p>
      </div>
      <div class="header-actions">
        <button v-if="canOpenDetainList" type="button" class="secondary" @click="goList">返回扣留车辆</button>
        <button type="button" class="secondary" @click="toggleAutoPrint">
          {{ autoPrint ? '关闭自动打印' : '开启自动打印' }}
        </button>
        <button type="button" :disabled="loading || !(printQueue.length || vehicles.length)" @click="onPrint">打印本页</button>
      </div>
    </div>

    <div class="panel filters no-print">
      <label>
        车牌
        <input
          v-model.trim="filters.plateNo"
          class="filter-control"
          placeholder="请输入车牌号"
          @keyup.enter="onQuery"
        />
      </label>
      <label>
        扣留编号
        <input
          v-model.trim="filters.detainNo"
          class="filter-control"
          placeholder="请输入扣留编号"
          @keyup.enter="onQuery"
        />
      </label>
      <label>
        状态
        <FilterSelect v-model="filters.status" :options="statusOptions" placeholder="全部状态" />
      </label>
      <div class="filter-actions">
        <button type="button" @click="onQuery">查询</button>
        <button type="button" class="secondary" @click="resetFilters">重置</button>
      </div>
    </div>

    <p v-if="error" class="error">{{ error }}</p>
    <p v-if="loading && !printQueue.length" class="loading-text">加载中…</p>
    <div v-else-if="printQueue.length" class="hangtag-grid">
      <div
        v-for="row in printQueue"
        :key="`print-${row.id}`"
        class="hangtag-cell"
        :class="{ printed: isHangtagPrinted(row) }"
      >
        <div class="hangtag-preview">
          <HangtagFace :record="row" />
        </div>
      </div>
    </div>
    <div v-else-if="!vehicles.length" class="panel empty-board">暂无入库吊牌</div>
    <div v-else class="hangtag-grid">
      <div
        v-for="row in vehicles"
        :key="row.id"
        class="hangtag-cell"
        :class="{ printed: isHangtagPrinted(row) }"
      >
        <div class="hangtag-preview">
          <HangtagFace :record="row" />
        </div>
        <span v-if="hangtagPrintLabel(row)" class="print-mark no-print">{{ hangtagPrintLabel(row) }}</span>
        <router-link
          class="tile-print no-print"
          :to="`/detained-vehicles/${row.id}/hangtag`"
          target="_blank"
        >
          单独打印
        </router-link>
      </div>
    </div>

    <PaginationBar
      v-if="!loading && !printQueue.length"
      class="no-print"
      :page="pagination.page"
      :size="pagination.size"
      :total="pagination.total"
      @update:page="onPageChange"
      @update:size="onSizeChange"
    />

    <div v-if="printSheets.length" class="hangtag-print-sheet">
      <div v-for="item in printSheets" :key="item.key" class="hangtag-cell">
        <div class="hangtag-preview">
          <HangtagFace :record="item.row" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../../stores/user'
import { listHangtags, listUnprintedHangtags, markHangtagsPrinted } from '../../api/detain'
import FilterSelect from '../../components/FilterSelect.vue'
import HangtagFace from '../../components/HangtagFace.vue'
import PaginationBar from '../../components/PaginationBar.vue'
import {
  HANGTAG_POLL_MS,
  autoPrintFinishHint,
  formatPollCountdown,
  readAutoPrintEnabled,
  remainingPollSeconds,
  shouldAutoFinishPrint,
  writeAutoPrintEnabled
} from '../../utils/hangtagAutoPrint'
import { hangtagPrintLabel, isHangtagPrinted } from '../../utils/hangtagPrintMark'
import { expandHangtagCopies } from '../../utils/hangtagCopies'

const router = useRouter()
const store = useUserStore()
const canOpenDetainList = store.hasPermission('detain:manage')
const vehicles = ref([])
const loading = ref(false)
const error = ref('')
const pagination = reactive({ page: 1, size: 20, total: 0 })
const filters = reactive({ plateNo: '', detainNo: '', status: '' })
const autoPrint = ref(readAutoPrintEnabled())
const printQueue = ref([])
const marking = ref(false)
const pollHint = ref('')
const countdownSec = ref(0)
let countdownTimer = null
let nextPollAt = 0
let polling = false

const printSheets = computed(() => expandHangtagCopies(printQueue.value.length ? printQueue.value : vehicles.value))

const statusOptions = [
  { value: '', label: '全部状态' },
  { value: 'IN_YARD', label: '未出场' },
  { value: 'OUT', label: '已出场' },
  { value: 'CLEARED', label: '已清理' }
]

async function loadList(silent = false) {
  if (!silent) loading.value = true
  error.value = ''
  try {
    const params = { page: pagination.page, size: pagination.size }
    if (filters.plateNo) params.plateNo = filters.plateNo
    if (filters.detainNo) params.detainNo = filters.detainNo
    if (filters.status) params.status = filters.status
    const res = await listHangtags(params)
    vehicles.value = res.data?.list || []
    pagination.total = res.data?.total || 0
  } catch (e) {
    vehicles.value = []
    pagination.total = 0
    error.value = e.response?.data?.message || e.message || '加载吊牌失败'
  } finally {
    if (!silent) loading.value = false
  }
}

async function waitForPrintReady() {
  await nextTick()
  await new Promise((resolve) => setTimeout(resolve, 300))
}

async function pollOnce() {
  if (polling || marking.value || printQueue.value.length) return
  polling = true
  try {
    await loadList(true)
    if (!autoPrint.value) {
      pollHint.value = ''
      return
    }
    const res = await listUnprintedHangtags()
    const list = res.data?.list || []
    if (!list.length) {
      pollHint.value = '暂无未打印吊牌'
      return
    }
    pollHint.value = `发现 ${list.length} 张未打印吊牌`
    printQueue.value = list
    await waitForPrintReady()
    window.print()
    await finishAutoPrint()
  } catch (e) {
    error.value = e.response?.data?.message || e.message || '检查未打印吊牌失败'
  } finally {
    polling = false
  }
}

function scheduleNextPoll() {
  nextPollAt = Date.now() + HANGTAG_POLL_MS
  countdownSec.value = remainingPollSeconds(nextPollAt)
}

function clearPollSchedule() {
  nextPollAt = 0
  countdownSec.value = 0
}

function tickCountdown() {
  if (!autoPrint.value || marking.value || printQueue.value.length || !nextPollAt) return
  countdownSec.value = remainingPollSeconds(nextPollAt)
  if (countdownSec.value > 0 || polling) return
  pollOnce().finally(() => {
    if (autoPrint.value && !marking.value && !printQueue.value.length) {
      scheduleNextPoll()
    }
  })
}

function toggleAutoPrint() {
  autoPrint.value = !autoPrint.value
  writeAutoPrintEnabled(autoPrint.value)
  if (autoPrint.value) {
    pollOnce().finally(() => {
      if (autoPrint.value && !marking.value && !printQueue.value.length) {
        scheduleNextPoll()
      }
    })
  } else {
    pollHint.value = ''
    clearPollSchedule()
  }
}

async function finishAutoPrint() {
  if (!shouldAutoFinishPrint(printQueue.value.length) || marking.value) return
  const ids = printQueue.value.map((row) => row.id).filter(Boolean)
  const count = ids.length
  if (!count) {
    printQueue.value = []
    return
  }
  marking.value = true
  try {
    await markHangtagsPrinted(ids)
    printQueue.value = []
    pollHint.value = autoPrintFinishHint(true, count)
    await loadList(true)
  } catch (e) {
    printQueue.value = []
    pollHint.value = autoPrintFinishHint(false, count)
    error.value = e.response?.data?.message || e.message || '标记已打印失败'
  } finally {
    marking.value = false
    if (autoPrint.value) scheduleNextPoll()
  }
}

function onAfterPrint() {
  if (shouldAutoFinishPrint(printQueue.value.length)) finishAutoPrint()
}

function onQuery() {
  pagination.page = 1
  loadList()
}

function resetFilters() {
  filters.plateNo = ''
  filters.detainNo = ''
  filters.status = ''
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

function onPrint() {
  window.print()
}

function goList() {
  router.push('/detained-vehicles')
}

onMounted(() => {
  loadList()
  if (autoPrint.value) {
    pollOnce().finally(() => {
      if (autoPrint.value && !marking.value && !printQueue.value.length) {
        scheduleNextPoll()
      }
    })
  }
  countdownTimer = window.setInterval(tickCountdown, 1000)
  window.addEventListener('afterprint', onAfterPrint)
})

onUnmounted(() => {
  if (countdownTimer) window.clearInterval(countdownTimer)
  window.removeEventListener('afterprint', onAfterPrint)
})
</script>

<style scoped>
.hangtag-board {
  min-height: 100%;
}

.counts {
  margin-top: 0.2rem;
  font-size: 0.8125rem;
  color: var(--text-secondary);
}

.countdown {
  font-weight: 600;
  color: var(--text-primary, #1f2937);
}

.filters {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 0.8rem 0.85rem;
  align-items: end;
  padding: 1rem 1.05rem;
  margin-bottom: 1rem;
  overflow: visible;
}

.filters label {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  font-size: 0.8rem;
  color: var(--text-secondary);
}

.filter-actions {
  display: flex;
  gap: 0.5rem;
}

.filter-actions button {
  height: 36px;
}

.hangtag-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(196px, 1fr));
  gap: 1rem 0.85rem;
  margin-bottom: 1rem;
}

.hangtag-print-sheet {
  display: none;
}

.hangtag-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.35rem;
}

.hangtag-preview {
  width: 196px;
  height: 280px;
}

.hangtag-preview :deep(.hangtag-face) {
  width: 100%;
  height: 100%;
  padding: 10px 12px 12px;
  border-radius: 10px;
  box-shadow: var(--shadow-sm);
}

.hangtag-preview :deep(.hangtag-hole) {
  width: 10px;
  height: 10px;
  margin-bottom: 34px;
}

.hangtag-cell.printed .hangtag-preview {
  filter: grayscale(1);
  opacity: 0.55;
}

.hangtag-cell.printed :deep(.hangtag-face) {
  background: #d1d5db;
  color: #4b5563;
  border-color: #9ca3af;
}

.print-mark {
  font-size: 0.75rem;
  font-weight: 700;
  color: #4b5563;
}

.hangtag-preview :deep(.hangtag-line) {
  font-size: 12px;
}

.hangtag-preview :deep(.hangtag-no) {
  font-size: 12.5px;
}

.hangtag-preview :deep(.hangtag-time) {
  margin-bottom: 6px;
}

.hangtag-preview :deep(.hangtag-qr) {
  width: 96px !important;
  height: 96px !important;
  margin-top: 8px;
}

.tile-print {
  font-size: 0.75rem;
  white-space: nowrap;
}

.empty-board {
  padding: 2rem 1rem;
  text-align: center;
  color: var(--text-secondary);
}

@media (max-width: 980px) {
  .filters {
    grid-template-columns: 1fr 1fr;
  }
}

@media print {
  .no-print,
  .page-header,
  .pagination-bar {
    display: none !important;
  }

  .hangtag-board {
    padding: 0;
  }

  .hangtag-grid {
    display: none !important;
  }

  .hangtag-print-sheet {
    display: block;
    margin: 0;
  }

  .hangtag-cell {
    break-inside: avoid;
    page-break-inside: avoid;
    break-after: page;
    page-break-after: always;
    width: 50mm;
    height: 70mm;
  }

  .hangtag-cell:last-child {
    break-after: auto;
    page-break-after: auto;
  }

  .hangtag-cell.printed .hangtag-preview,
  .hangtag-cell.printed :deep(.hangtag-face) {
    filter: none;
    opacity: 1;
    background: #fff;
    color: #111;
  }

  .hangtag-preview {
    width: 50mm;
    height: 70mm;
  }

  .hangtag-preview :deep(.hangtag-face) {
    width: 50mm;
    height: 70mm;
    padding: 2.4mm 2.6mm 2.6mm;
    border-radius: 2.2mm;
    box-shadow: none;
  }

  .hangtag-preview :deep(.hangtag-hole) {
    width: 2.4mm;
    height: 2.4mm;
    margin-bottom: 7.7mm;
  }

  .hangtag-preview :deep(.hangtag-line),
  .hangtag-preview :deep(.hangtag-no) {
    font-size: 2.5mm;
  }

  .hangtag-preview :deep(.hangtag-no) {
    font-size: 2.65mm;
  }

  .hangtag-preview :deep(.hangtag-time) {
    margin-bottom: 1.3mm;
  }

  .hangtag-preview :deep(.hangtag-qr) {
    width: 26mm !important;
    height: 26mm !important;
    margin-top: 1.6mm;
  }
}
</style>

<style>
@page {
  size: 50mm 70mm;
  margin: 0;
}
</style>
