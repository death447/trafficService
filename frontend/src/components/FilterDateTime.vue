<template>
  <div ref="rootRef" class="filter-datetime">
    <button
      type="button"
      class="filter-control filter-datetime-btn"
      :class="{ open, filled: !!modelValue }"
      @click="toggle"
    >
      <span>{{ displayText }}</span>
      <svg class="calendar-icon" viewBox="0 0 16 16" aria-hidden="true">
        <rect x="2" y="3.2" width="12" height="10.6" rx="1.6" fill="none" stroke="currentColor" stroke-width="1.3" />
        <path d="M2 6.4h12M5.2 2.2v2.2M10.8 2.2v2.2" fill="none" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" />
      </svg>
    </button>
    <Teleport to="body">
      <div v-if="open" ref="panelRef" class="filter-datetime-panel" :style="panelStyle">
        <div class="cal-head">
          <button type="button" class="cal-nav" @click="moveMonth(-1)">‹</button>
          <strong>{{ title }}</strong>
          <button type="button" class="cal-nav" @click="moveMonth(1)">›</button>
        </div>
        <div class="cal-week">
          <span v-for="day in weekdays" :key="day">{{ day }}</span>
        </div>
        <div class="cal-grid">
          <button
            v-for="cell in cells"
            :key="cell.date"
            type="button"
            class="cal-day"
            :class="{ muted: !cell.inMonth, today: cell.date === today, active: cell.date === draftDate }"
            @click="draftDate = cell.date"
          >
            {{ cell.day }}
          </button>
        </div>
        <div class="cal-time">
          <label>
            时
            <select v-model="draftHour">
              <option v-for="hour in hours" :key="hour" :value="hour">{{ hour }}</option>
            </select>
          </label>
          <span>:</span>
          <label>
            分
            <select v-model="draftMinute">
              <option v-for="minute in minutes" :key="minute" :value="minute">{{ minute }}</option>
            </select>
          </label>
        </div>
        <div class="cal-actions">
          <button type="button" class="ghost" @click="clearValue">清空</button>
          <button type="button" class="secondary" @click="pickToday">今天</button>
          <button type="button" @click="confirm">确定</button>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  formatFilterDateTime,
  monthCells,
  monthTitle,
  pad2,
  parseFilterDateTime,
  shiftMonth,
  todayDate,
  toFilterDateTime,
  weekdayLabels
} from '../utils/filterDateTime'

const props = defineProps({
  modelValue: { type: String, default: '' },
  placeholder: { type: String, default: '选择时间' }
})

const emit = defineEmits(['update:modelValue'])

const rootRef = ref(null)
const panelRef = ref(null)
const open = ref(false)
const panelStyle = ref({})
const viewYear = ref(new Date().getFullYear())
const viewMonth = ref(new Date().getMonth())
const draftDate = ref('')
const draftHour = ref('00')
const draftMinute = ref('00')

const weekdays = weekdayLabels()
const hours = Array.from({ length: 24 }, (_, i) => pad2(i))
const minutes = Array.from({ length: 60 }, (_, i) => pad2(i))
const today = computed(() => todayDate())
const title = computed(() => monthTitle(viewYear.value, viewMonth.value))
const cells = computed(() => monthCells(viewYear.value, viewMonth.value))
const displayText = computed(() => formatFilterDateTime(props.modelValue) || props.placeholder)

function syncDraft() {
  const parsed = parseFilterDateTime(props.modelValue)
  const now = new Date()
  if (parsed) {
    draftDate.value = parsed.date
    draftHour.value = parsed.hour
    draftMinute.value = parsed.minute
    const [year, month] = parsed.date.split('-').map(Number)
    viewYear.value = year
    viewMonth.value = month - 1
    return
  }
  draftDate.value = todayDate(now)
  draftHour.value = pad2(now.getHours())
  draftMinute.value = pad2(now.getMinutes())
  viewYear.value = now.getFullYear()
  viewMonth.value = now.getMonth()
}

function placePanel() {
  const trigger = rootRef.value?.querySelector('button')
  if (!trigger) return
  const rect = trigger.getBoundingClientRect()
  const panelWidth = 292
  const panelHeight = 368
  let left = rect.left
  if (left + panelWidth > window.innerWidth - 12) left = window.innerWidth - panelWidth - 12
  const openUp = rect.bottom + 8 + panelHeight > window.innerHeight && rect.top > panelHeight
  panelStyle.value = {
    position: 'fixed',
    left: `${Math.round(Math.max(12, left))}px`,
    top: openUp ? `${Math.round(rect.top - panelHeight - 8)}px` : `${Math.round(rect.bottom + 8)}px`,
    zIndex: 40
  }
}

function close() {
  open.value = false
}

async function toggle() {
  open.value = !open.value
  if (open.value) {
    syncDraft()
    await nextTick()
    placePanel()
  }
}

function moveMonth(delta) {
  const next = shiftMonth(viewYear.value, viewMonth.value, delta)
  viewYear.value = next.year
  viewMonth.value = next.monthIndex
}

function pickToday() {
  const now = new Date()
  draftDate.value = todayDate(now)
  draftHour.value = pad2(now.getHours())
  draftMinute.value = pad2(now.getMinutes())
  viewYear.value = now.getFullYear()
  viewMonth.value = now.getMonth()
}

function clearValue() {
  emit('update:modelValue', '')
  close()
}

function confirm() {
  emit('update:modelValue', toFilterDateTime(draftDate.value, draftHour.value, draftMinute.value))
  close()
}

function onPointerDown(event) {
  if (!open.value) return
  const target = event.target
  if (rootRef.value?.contains(target) || panelRef.value?.contains(target)) return
  close()
}

function onKeydown(event) {
  if (event.key === 'Escape') close()
}

watch(open, (value) => {
  if (value) {
    window.addEventListener('scroll', placePanel, true)
    window.addEventListener('resize', placePanel)
  } else {
    window.removeEventListener('scroll', placePanel, true)
    window.removeEventListener('resize', placePanel)
  }
})

onMounted(() => {
  document.addEventListener('mousedown', onPointerDown)
  document.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', onPointerDown)
  document.removeEventListener('keydown', onKeydown)
  window.removeEventListener('scroll', placePanel, true)
  window.removeEventListener('resize', placePanel)
})
</script>

<style scoped>
.filter-datetime {
  width: 100%;
}

.filter-datetime-btn {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.4rem;
  width: 100%;
  padding: 0 0.7rem;
  text-align: left;
  cursor: pointer;
  color: var(--text-secondary);
}

.filter-datetime-btn:hover {
  background: #fff;
}

.filter-datetime-btn.filled,
.filter-datetime-btn.open {
  color: var(--text);
}

.filter-datetime-btn.open {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px rgba(47, 143, 206, 0.15);
}

.calendar-icon {
  width: 15px;
  height: 15px;
  flex: none;
  color: #94a3b8;
}

.filter-datetime-btn.open .calendar-icon {
  color: var(--accent);
}
</style>

<style>
.filter-datetime-panel {
  width: 292px;
  padding: 0.75rem;
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 10px;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.14);
}

.filter-datetime-panel .cal-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 0.55rem;
}

.filter-datetime-panel .cal-head strong {
  font-size: 0.9rem;
  font-weight: 600;
}

.filter-datetime-panel .cal-nav {
  width: 28px;
  height: 28px;
  padding: 0;
  background: var(--bg-muted);
  color: var(--text);
}

.filter-datetime-panel .cal-nav:hover {
  background: #e8eef6;
}

.filter-datetime-panel .cal-week,
.filter-datetime-panel .cal-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 0.15rem;
}

.filter-datetime-panel .cal-week {
  margin-bottom: 0.25rem;
  color: var(--text-secondary);
  font-size: 0.75rem;
  text-align: center;
}

.filter-datetime-panel .cal-day {
  height: 30px;
  padding: 0;
  background: transparent;
  color: var(--text);
  border-radius: 6px;
  font-size: 0.8125rem;
}

.filter-datetime-panel .cal-day:hover {
  background: var(--bg-muted);
  color: var(--text);
}

.filter-datetime-panel .cal-day.active:hover {
  background: var(--accent-hover);
  color: #fff;
}

.filter-datetime-panel .cal-day.muted {
  color: #94a3b8;
}

.filter-datetime-panel .cal-day.today {
  box-shadow: inset 0 0 0 1px var(--accent);
}

.filter-datetime-panel .cal-day.active {
  background: var(--accent);
  color: #fff;
}

.filter-datetime-panel .cal-time {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.4rem;
  margin-top: 0.7rem;
}

.filter-datetime-panel .cal-time label {
  display: flex;
  align-items: center;
  gap: 0.3rem;
  color: var(--text-secondary);
  font-size: 0.8rem;
}

.filter-datetime-panel .cal-time select {
  min-width: 68px;
  height: 32px;
  padding: 0 1.4rem 0 0.5rem;
  border: 1px solid var(--border-strong);
  border-radius: 6px;
  background: #fff url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='12' height='12' viewBox='0 0 12 12'%3E%3Cpath d='M2.2 4.2 6 8l3.8-3.8' fill='none' stroke='%2394a3b8' stroke-width='1.4' stroke-linecap='round'/%3E%3C/svg%3E") no-repeat right 0.4rem center;
  color: var(--text);
  font-family: inherit;
  appearance: none;
}

.filter-datetime-panel .cal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.4rem;
  margin-top: 0.7rem;
}

.filter-datetime-panel .cal-actions button {
  padding: 0.32rem 0.7rem;
}
</style>
