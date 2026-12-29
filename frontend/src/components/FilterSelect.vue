<template>
  <div ref="rootRef" class="filter-select">
    <button
      type="button"
      class="filter-control filter-select-btn"
      :class="{ open, filled: !!modelValue }"
      :aria-expanded="open"
      @click="toggle"
    >
      <span>{{ selectedLabel }}</span>
      <svg class="chevron" viewBox="0 0 12 12" aria-hidden="true">
        <path d="M2.2 4.2 6 8l3.8-3.8" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" />
      </svg>
    </button>
    <Teleport to="body">
      <ul
        v-if="open"
        ref="menuRef"
        class="filter-select-menu"
        :style="menuStyle"
        role="listbox"
      >
        <li
          v-for="item in options"
          :key="String(item.value)"
          role="option"
          :aria-selected="item.value === modelValue"
          :class="{ active: item.value === modelValue }"
          @mousedown.prevent="choose(item.value)"
        >
          {{ item.label }}
        </li>
      </ul>
    </Teleport>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

const props = defineProps({
  modelValue: { type: [String, Number], default: '' },
  options: { type: Array, default: () => [] },
  placeholder: { type: String, default: '全部' }
})

const emit = defineEmits(['update:modelValue'])

const rootRef = ref(null)
const menuRef = ref(null)
const open = ref(false)
const menuStyle = ref({})

const selectedLabel = computed(() => {
  const hit = props.options.find((item) => String(item.value) === String(props.modelValue))
  return hit ? hit.label : props.placeholder
})

function placeMenu() {
  const trigger = rootRef.value?.querySelector('button')
  if (!trigger) return
  const rect = trigger.getBoundingClientRect()
  const menuHeight = Math.min(240, props.options.length * 36 + 8)
  const openUp = rect.bottom + 6 + menuHeight > window.innerHeight && rect.top > menuHeight
  menuStyle.value = {
    position: 'fixed',
    left: `${Math.round(rect.left)}px`,
    top: openUp ? `${Math.round(rect.top - menuHeight - 6)}px` : `${Math.round(rect.bottom + 6)}px`,
    width: `${Math.round(rect.width)}px`,
    zIndex: 40
  }
}

function close() {
  open.value = false
}

async function toggle() {
  open.value = !open.value
  if (open.value) {
    await nextTick()
    placeMenu()
  }
}

function choose(value) {
  emit('update:modelValue', value)
  close()
}

function onPointerDown(event) {
  if (!open.value) return
  const target = event.target
  if (rootRef.value?.contains(target) || menuRef.value?.contains(target)) return
  close()
}

function onKeydown(event) {
  if (event.key === 'Escape') close()
}

watch(open, (value) => {
  if (value) {
    window.addEventListener('scroll', placeMenu, true)
    window.addEventListener('resize', placeMenu)
  } else {
    window.removeEventListener('scroll', placeMenu, true)
    window.removeEventListener('resize', placeMenu)
  }
})

onMounted(() => {
  document.addEventListener('mousedown', onPointerDown)
  document.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', onPointerDown)
  document.removeEventListener('keydown', onKeydown)
  window.removeEventListener('scroll', placeMenu, true)
  window.removeEventListener('resize', placeMenu)
})
</script>

<style scoped>
.filter-select {
  width: 100%;
}

.filter-select-btn {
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

.filter-select-btn:hover {
  background: #fff;
}

.filter-select-btn.filled,
.filter-select-btn.open {
  color: var(--text);
}

.filter-select-btn.open {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px rgba(47, 143, 206, 0.15);
}

.chevron {
  width: 12px;
  height: 12px;
  flex: none;
  color: #94a3b8;
}

.filter-select-btn.open .chevron {
  transform: rotate(180deg);
  color: var(--accent);
}
</style>

<style>
.filter-select-menu {
  margin: 0;
  padding: 0.3rem;
  list-style: none;
  background: #fff;
  border: 1px solid var(--border);
  border-radius: 8px;
  box-shadow: 0 10px 28px rgba(15, 23, 42, 0.12);
  max-height: 240px;
  overflow: auto;
}

.filter-select-menu li {
  padding: 0.45rem 0.6rem;
  border-radius: 6px;
  font-size: 0.875rem;
  color: var(--text);
  cursor: pointer;
}

.filter-select-menu li:hover {
  background: var(--bg-muted);
}

.filter-select-menu li.active {
  background: var(--accent-soft);
  color: var(--accent-hover);
  font-weight: 600;
}
</style>
