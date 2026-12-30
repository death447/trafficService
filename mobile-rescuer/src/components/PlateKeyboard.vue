<template>
  <view v-if="visible" class="mask" @click="onCancel">
    <view class="sheet" @click.stop>
      <view class="bar">
        <text class="cancel" @click="onCancel">取消</text>
        <text class="title">车牌号键盘</text>
        <text class="ok" @click="onConfirm">确定</text>
      </view>
      <view class="draft">{{ state.draft || ' ' }}</view>
      <view v-for="(row, ri) in rows" :key="ri" class="row">
        <view
          v-for="key in row"
          :key="key"
          class="key"
          @click="onKey(key)"
        >{{ key }}</view>
      </view>
      <view class="row">
        <view class="key wide" @click="onKey('toggle')">中/英</view>
        <view v-for="key in lastRow" :key="key" class="key" @click="onKey(key)">{{ key }}</view>
        <view class="key wide delete" @click="onKey('delete')">删除</view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import {
  LETTER_ROWS,
  PROVINCE_ROWS,
  cancelPlateKeyboard,
  confirmPlateKeyboard,
  openPlateKeyboard,
  pressPlateKey
} from '../utils/plateKeyboard.js'

const props = defineProps({
  visible: { type: Boolean, default: false },
  modelValue: { type: String, default: '' }
})
const emit = defineEmits(['update:modelValue', 'close'])

const state = ref(openPlateKeyboard(''))

watch(
  () => props.visible,
  (open) => {
    if (open) state.value = openPlateKeyboard(props.modelValue)
  }
)

const rows = computed(() => (state.value.mode === 'zh' ? PROVINCE_ROWS.slice(0, 3) : LETTER_ROWS.slice(0, 3)))
const lastRow = computed(() => (state.value.mode === 'zh' ? PROVINCE_ROWS[3] : LETTER_ROWS[3]))

function onKey(key) {
  state.value = pressPlateKey(state.value, key)
}

function onConfirm() {
  emit('update:modelValue', confirmPlateKeyboard(state.value))
  emit('close')
}

function onCancel() {
  cancelPlateKeyboard(state.value)
  emit('close')
}
</script>

<style scoped>
.mask {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.35);
  z-index: 50;
  display: flex;
  align-items: flex-end;
  touch-action: manipulation;
}
.sheet {
  width: 100%;
  background: #d1d5db;
  padding-bottom: env(safe-area-inset-bottom);
}
.bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20rpx 28rpx;
  background: #fff;
}
.cancel {
  color: #666;
  font-size: 30rpx;
  touch-action: manipulation;
}
.title {
  color: #888;
  font-size: 28rpx;
}
.ok {
  color: #2979ff;
  font-size: 30rpx;
  touch-action: manipulation;
}
.draft {
  margin: 12rpx 16rpx 0;
  min-height: 56rpx;
  line-height: 56rpx;
  text-align: center;
  background: #fff;
  border-radius: 8rpx;
  font-size: 32rpx;
}
.row {
  display: flex;
  gap: 8rpx;
  padding: 8rpx 10rpx 0;
}
.row:last-child {
  padding-bottom: 16rpx;
}
.key {
  flex: 1;
  height: 76rpx;
  line-height: 76rpx;
  text-align: center;
  background: #fff;
  border-radius: 8rpx;
  font-size: 30rpx;
  color: #222;
  touch-action: manipulation;
}
.key.wide {
  flex: 1.6;
  background: #c5c9d1;
  font-size: 26rpx;
}
</style>
