<template>
  <view class="page" v-if="record">
    <view class="card">
      <view class="row-between">
        <text class="title">{{ record.detainNo || '扣押编号未填' }}</text>
        <text class="status" :class="{ 'status-muted': record.status !== 'IN_YARD' }">
          {{ statusText(record.status) }}
        </text>
      </view>
      <view class="line">入场编号：{{ record.entryNo || '-' }}</view>
      <view class="line">车牌：{{ record.plateNo || '-' }}</view>
      <view class="line">状态更新：{{ formatTime(record.updateTime) }}</view>
    </view>

    <view class="card">
      <view class="section-title">车辆信息</view>
      <view class="line">厂牌型号：{{ record.brandModel || '-' }}</view>
      <view class="line">车辆类型：{{ record.vehicleType || '-' }}</view>
      <view class="line">车辆颜色：{{ record.vehicleColor || '-' }}</view>
      <view class="line">行驶里程：{{ record.mileage || '-' }}</view>
      <view class="line">车辆保护：{{ record.importantEquipment || '-' }}</view>
      <view class="line">有无钥匙：{{ keyText(record.hasKey) }}</view>
      <view class="line">钥匙编号：{{ record.keyNo || '-' }}</view>
    </view>

    <view class="card">
      <view class="section-title">施救信息</view>
      <view class="line">扣押部门：{{ record.detainDept || '-' }}</view>
      <view class="line">施救人员：{{ record.rescuerName || '-' }}</view>
      <view class="line">施救原因：{{ reasonText(record.rescueReason) }}</view>
      <view class="line">施救方式：{{ record.rescueMethod || '-' }}</view>
      <view class="line">施救时间：{{ formatTime(record.rescueTime) }}</view>
      <view class="line">施救地点：{{ record.rescueAddress || '-' }}</view>
    </view>

    <view class="card">
      <view class="section-title">停放信息</view>
      <view class="line">停放场地：{{ record.parkingLotName || '-' }}</view>
      <view class="line">停放区域：{{ record.parkingAreaName || '-' }}</view>
      <view class="line">车位编号：{{ record.stallNo || '-' }}</view>
      <view class="line">原区域：{{ record.sourceArea || '-' }}</view>
      <view class="line">入库时间：{{ formatTime(record.inTime) }}</view>
      <view class="line">出场时间：{{ formatTime(record.outTime) }}</view>
      <view class="line">清理时间：{{ formatTime(record.clearedAt) }}</view>
      <view class="line">经办人员：入库 {{ record.operatorInName || '-' }} · 出场 {{ record.operatorOutName || '-' }}</view>
      <view class="line">关联工单号：{{ record.orderNo || orderId || '-' }}</view>
      <view class="line">备注：{{ record.remark || '-' }}</view>
    </view>

    <view class="card">
      <view class="section-title">现场照片</view>
      <view class="media-grid" v-if="sceneMedias.length">
        <image
          v-for="m in sceneMedias"
          :key="'s' + m.id"
          class="thumb"
          :src="mediaUrl(m.filePath)"
          mode="aspectFill"
          @click="preview(sceneMedias, m.filePath)"
        />
      </view>
      <view v-else class="muted">暂无</view>

      <view class="section-title" style="margin-top: 24rpx">入场照片</view>
      <view class="media-grid" v-if="parkMedias.length">
        <image
          v-for="m in parkMedias"
          :key="'p' + m.id"
          class="thumb"
          :src="mediaUrl(m.filePath)"
          mode="aspectFill"
          @click="preview(parkMedias, m.filePath)"
        />
      </view>
      <view v-else class="muted">暂无</view>

      <view class="section-title" style="margin-top: 24rpx">出场照片</view>
      <view class="media-grid" v-if="outMedias.length">
        <image
          v-for="m in outMedias"
          :key="'o' + m.id"
          class="thumb"
          :src="mediaUrl(m.filePath)"
          mode="aspectFill"
          @click="preview(outMedias, m.filePath)"
        />
      </view>
      <view v-else class="muted">暂无</view>
      <view class="section-title" style="margin-top: 24rpx">清理照片</view>
      <view class="media-grid" v-if="clearMedias.length">
        <image
          v-for="m in clearMedias"
          :key="'c' + m.id"
          class="thumb"
          :src="mediaUrl(m.filePath)"
          mode="aspectFill"
          @click="preview(clearMedias, m.filePath)"
        />
      </view>
      <view v-else class="muted">暂无</view>
    </view>

    <view v-if="canEdit" class="btn-primary" @click="goEdit">编辑入库信息</view>
    <view v-else-if="record.status !== 'IN_YARD'" class="muted center-tip">已出场/已清理的记录不可编辑</view>
    <view class="btn-ghost" style="margin-top: 24rpx" @click="goBack">返回</view>
  </view>

  <view v-else-if="loading" class="page muted center">加载中…</view>
  <view v-else class="page muted center">
    <view>{{ notFound ? '未找到入库记录' : (loadError || '加载失败') }}</view>
    <view class="btn-ghost retry" @click="load">重试</view>
  </view>
</template>

<script setup>
import { computed, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { getDetainDetail, listDetainMedia } from '../../api/rescuer'
import { mediaUrl } from '../../utils/request'
import { requirePageAccess } from '../../utils/guard.js'

const detainId = ref(null)
const orderId = ref('')
const readonly = ref(false)
const record = ref(null)
const medias = ref([])
const loading = ref(true)
const loadError = ref('')
const notFound = ref(false)

const canEdit = computed(() => record.value?.status === 'IN_YARD' && !readonly.value)
const sceneMedias = computed(() => (medias.value || []).filter((m) => m.bizType === 'SCENE'))
const parkMedias = computed(() => (medias.value || []).filter((m) => m.bizType === 'PARK'))
const outMedias = computed(() => (medias.value || []).filter((m) => m.bizType === 'OUT'))
const clearMedias = computed(() => (medias.value || []).filter((m) => m.bizType === 'CLEAR'))

function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 19)
}

function statusText(status) {
  const map = { IN_YARD: '未出场', OUT: '已出场', CLEARED: '已清理' }
  return map[status] || status || '-'
}

function keyText(v) {
  if (v === 'YES') return '有'
  if (v === 'NO') return '无'
  return v || '-'
}

function reasonText(v) {
  const map = { ACCIDENT: '事故', ILLEGAL: '违法', RESCUE: '救援' }
  return map[v] || v || '-'
}

function preview(list, filePath) {
  const urls = list.map((m) => mediaUrl(m.filePath))
  uni.previewImage({ urls, current: mediaUrl(filePath) })
}

onLoad((q) => {
  detainId.value = q.id
  orderId.value = q.orderId || ''
  readonly.value = q.readonly === '1'
})

onShow(() => {
  if (!requirePageAccess('rescuer')) return
  load()
})

function goEdit() {
  if (!detainId.value) return
  const oid = orderId.value || record.value?.dispatchOrderId
  if (!oid) {
    uni.showToast({ title: '缺少工单信息，无法编辑', icon: 'none' })
    return
  }
  uni.navigateTo({ url: `/pages/task/park?id=${oid}&detainId=${detainId.value}` })
}

function goBack() {
  uni.navigateBack()
}

async function load() {
  loading.value = true
  loadError.value = ''
  notFound.value = false
  if (!detainId.value) {
    record.value = null
    notFound.value = true
    loading.value = false
    return
  }
  try {
    const res = await getDetainDetail(detainId.value)
    record.value = res.data || null
    if (!record.value) {
      notFound.value = true
    } else {
      if (!orderId.value && record.value.dispatchOrderId) {
        orderId.value = String(record.value.dispatchOrderId)
      }
      try {
        const mediaRes = await listDetainMedia(detainId.value)
        medias.value = mediaRes.data || []
      } catch (_) {
        medias.value = []
      }
    }
  } catch (e) {
    record.value = null
    const msg = (e && e.message) || ''
    if (/不存在|未找到/.test(msg)) {
      notFound.value = true
    } else {
      loadError.value = msg || '加载失败'
    }
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.title {
  font-size: 32rpx;
  font-weight: 600;
}
.status {
  padding: 4rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  color: #1b7f3b;
  background: #e6f5ec;
}
.status-muted {
  color: #8a93a5;
  background: #eef1f5;
}
.section-title {
  font-size: 28rpx;
  font-weight: 600;
  margin-bottom: 12rpx;
}
.line {
  margin-top: 12rpx;
  font-size: 27rpx;
  line-height: 1.5;
  color: #333;
}
.center {
  text-align: center;
  padding: 80rpx 0;
}
.center-tip {
  text-align: center;
  padding: 16rpx 0;
}
.retry {
  margin-top: 24rpx;
}
.media-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
  margin-top: 12rpx;
}
.thumb {
  width: 180rpx;
  height: 180rpx;
  border-radius: 12rpx;
  background: #eee;
}
</style>
