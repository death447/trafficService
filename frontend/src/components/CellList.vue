<template>
  <ul v-if="items && items.length" class="cell-list">
    <li v-for="(item, idx) in items" :key="idx">{{ item }}</li>
  </ul>
  <span v-else class="cell-empty">{{ emptyText }}</span>
</template>

<script setup>
defineProps({
  items: { type: Array, default: () => [] },
  emptyText: { type: String, default: '—' }
})
</script>

<style scoped>
.cell-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
  padding: 0;
  list-style: none;
  white-space: nowrap;
}

.cell-list li {
  line-height: 1.45;
}

.cell-empty {
  color: inherit;
}
</style>
