<template>
  <view class="media-thumb" :class="{ file: !image }" @click="onTap">
    <image v-if="image" class="thumb" :src="src" mode="aspectFill" />
    <text v-else class="file-name">{{ label }}</text>
  </view>
</template>

<script setup>
import { computed } from 'vue'
import { attachmentLabel, isImageMedia } from '../utils/mediaKind.js'
import { downloadAttachment, mediaUrl } from '../utils/request'

const props = defineProps({
  path: { type: String, default: '' },
  name: { type: String, default: '' },
  local: { type: Boolean, default: false }
})

const emit = defineEmits(['preview'])

const image = computed(() => isImageMedia(props.path, props.name))
const src = computed(() => (props.local ? props.path : mediaUrl(props.path)))
const label = computed(() => attachmentLabel(props.path, props.name))

function onTap() {
  if (image.value) {
    emit('preview')
    return
  }
  downloadAttachment(props.local ? props.path : mediaUrl(props.path), label.value)
}
</script>

<style scoped>
.media-thumb {
  width: 160rpx;
  height: 160rpx;
}
.thumb {
  width: 160rpx;
  height: 160rpx;
  border-radius: 12rpx;
  background: #f0f3f8;
}
.file-name {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 160rpx;
  height: 160rpx;
  padding: 12rpx;
  box-sizing: border-box;
  border-radius: 12rpx;
  background: #f0f3f8;
  color: #2979ff;
  font-size: 22rpx;
  text-align: center;
  word-break: break-all;
}
</style>
