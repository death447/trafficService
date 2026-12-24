<template>
  <view>
    <view class="brand-row">
      <input
        class="field-input"
        :value="modelValue"
        :placeholder="placeholder"
        @input="onInput"
      />
      <view class="brand-btn" @click="open = true">选择品牌</view>
    </view>
    <view v-if="open" class="mask" @click="open = false">
      <view class="sheet" @click.stop>
        <view class="sheet-head">
          <text>选择品牌</text>
          <text class="close" @click="open = false">关闭</text>
        </view>
        <scroll-view scroll-x class="letters" :show-scrollbar="false">
          <text
            v-for="letter in letters"
            :key="letter"
            class="letter"
            :class="{ on: letter === active }"
            @click="active = letter"
          >{{ letter }}</text>
        </scroll-view>
        <scroll-view scroll-y class="list">
          <view v-for="item in shown" :key="item.name" class="item" @click="choose(item)">{{ item.name }}</view>
          <view v-if="!shown.length" class="empty">暂无品牌</view>
        </scroll-view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from 'vue'

const props = defineProps({
  modelValue: { type: String, default: '' },
  brands: { type: Array, default: () => [] },
  placeholder: { type: String, default: '请选择或填写厂牌型号' }
})
const emit = defineEmits(['update:modelValue'])

const open = ref(false)
const active = ref('')

const letters = computed(() => {
  const set = new Set()
  for (const item of props.brands || []) {
    const letter = String(item.remark || '').trim().toUpperCase()
    if (letter) set.add(letter)
  }
  return [...set].sort()
})

const shown = computed(() => {
  const letter = active.value
  return (props.brands || []).filter((item) => String(item.remark || '').trim().toUpperCase() === letter)
})

watch(letters, (list) => {
  if (!list.includes(active.value)) active.value = list[0] || ''
}, { immediate: true })

function onInput(e) {
  emit('update:modelValue', e.detail?.value ?? '')
}

function choose(item) {
  emit('update:modelValue', item.name || '')
  open.value = false
}
</script>

<style scoped>
.brand-row {
  display: flex;
  gap: 16rpx;
  align-items: center;
}
.brand-row .field-input {
  flex: 1;
}
.brand-btn {
  flex: none;
  padding: 12rpx 20rpx;
  border: 1px solid #2979ff;
  border-radius: 8rpx;
  color: #2979ff;
  font-size: 26rpx;
}
.mask {
  position: fixed;
  left: 0;
  right: 0;
  top: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.45);
  z-index: 30;
  display: flex;
  align-items: flex-end;
}
.sheet {
  width: 100%;
  max-height: 70vh;
  background: #fff;
  border-radius: 24rpx 24rpx 0 0;
  padding: 24rpx 24rpx 32rpx;
  box-sizing: border-box;
}
.sheet-head {
  display: flex;
  justify-content: space-between;
  font-size: 30rpx;
  font-weight: 600;
  margin-bottom: 16rpx;
}
.close {
  color: #666;
  font-weight: 400;
}
.letters {
  white-space: nowrap;
  margin-bottom: 12rpx;
}
.letter {
  display: inline-block;
  min-width: 48rpx;
  margin-right: 8rpx;
  padding: 8rpx 0;
  text-align: center;
  color: #666;
  font-size: 26rpx;
}
.letter.on {
  color: #2979ff;
  font-weight: 600;
}
.list {
  height: 48vh;
}
.item {
  padding: 22rpx 8rpx;
  border-bottom: 1px solid #f0f0f0;
  font-size: 30rpx;
}
.empty {
  padding: 40rpx 0;
  color: #999;
  text-align: center;
}
</style>
