<template>
  <view class="page page-submit" v-if="record">
    <view class="card">
      <view class="row-top">
        <view class="plate-line">{{ record.plateNo || '无牌' }}</view>
        <view class="pill" :class="statusClass(record.status)">{{ statusText(record.status) }}</view>
      </view>
      <view class="kv"><text class="k">入场编号</text><text class="v">{{ record.entryNo || '-' }}</text></view>
      <view class="kv"><text class="k">强凭编号</text><text class="v">{{ record.detainNo || '-' }}</text></view>
    </view>
    <view class="card">
      <view class="section">车辆信息</view>
      <view class="kv"><text class="k">车辆类型</text><text class="v">{{ record.vehicleType || '-' }}</text></view>
      <view class="kv"><text class="k">车辆颜色</text><text class="v">{{ record.vehicleColor || '-' }}</text></view>
      <view class="kv"><text class="k">车辆号码</text><text class="v">{{ record.plateNo || '无牌' }}</text></view>
      <view class="kv"><text class="k">厂牌型号</text><text class="v">{{ record.brandModel || '-' }}</text></view>
      <view class="kv"><text class="k">行驶里程</text><text class="v">{{ mileageText(record.mileage) }}</text></view>
      <view class="kv"><text class="k">车辆保护</text><text class="v">{{ record.importantEquipment || '-' }}</text></view>
      <view class="kv"><text class="k">有无钥匙</text><text class="v">{{ keyText(record.hasKey) }}</text></view>
      <view class="kv"><text class="k">钥匙编号</text><text class="v">{{ record.keyNo || '-' }}</text></view>
    </view>
    <view class="card">
      <view class="section">施救信息</view>
      <view class="kv"><text class="k">扣押部门</text><text class="v">{{ record.detainDept || '-' }}</text></view>
      <view class="kv"><text class="k">施救人员</text><text class="v">{{ record.rescuerName || '-' }}</text></view>
      <view class="kv"><text class="k">施救原因</text><text class="v">{{ reasonText(record.rescueReason) }}</text></view>
      <view class="kv"><text class="k">施救方式</text><text class="v">{{ record.rescueMethod || '-' }}</text></view>
      <view class="kv"><text class="k">施救时间</text><text class="v">{{ formatTime(record.rescueTime) }}</text></view>
      <view class="kv"><text class="k">施救地点</text><text class="v">{{ record.rescueAddress || '-' }}</text></view>
    </view>
    <view class="card">
      <view class="section">停放信息</view>
      <view class="kv"><text class="k">停放场地</text><text class="v">{{ record.parkingLotName || '-' }}</text></view>
      <view class="kv"><text class="k">停放区域</text><text class="v">{{ record.parkingAreaName || '-' }}</text></view>
      <view class="kv"><text class="k">车位编号</text><text class="v">{{ record.stallNo || '-' }}</text></view>
      <view class="kv"><text class="k">关联工单</text><text class="v">{{ record.orderNo || '未关联' }}</text></view>
      <view class="kv"><text class="k">出场时间</text><text class="v">{{ formatTime(record.outTime) }}</text></view>
      <view class="kv"><text class="k">清理时间</text><text class="v">{{ formatTime(record.clearedAt) }}</text></view>
      <view class="kv"><text class="k">入库经办</text><text class="v">{{ record.operatorInName || '-' }}</text></view>
      <view class="kv"><text class="k">出场经办</text><text class="v">{{ record.operatorOutName || '-' }}</text></view>
      <view class="kv"><text class="k">备注</text><text class="v">{{ record.remark || '-' }}</text></view>
    </view>
    <view class="card">
      <view class="line">现场照片</view>
      <view class="media-grid" v-if="sceneMedias.length">
        <MediaThumb
          v-for="m in sceneMedias"
          :key="m.id"
          :path="m.filePath"
          @preview="preview(sceneMedias, m.filePath)"
        />
      </view>
      <view v-else class="muted">暂无</view>
      <view class="line" style="margin-top: 24rpx">入场照片</view>
      <view class="media-grid" v-if="parkMedias.length">
        <MediaThumb
          v-for="m in parkMedias"
          :key="m.id"
          :path="m.filePath"
          @preview="preview(parkMedias, m.filePath)"
        />
      </view>
      <view v-else class="muted">暂无</view>
      <view class="line" style="margin-top: 24rpx">出场照片</view>
      <view class="media-grid" v-if="outMedias.length">
        <MediaThumb
          v-for="m in outMedias"
          :key="m.id"
          :path="m.filePath"
          @preview="preview(outMedias, m.filePath)"
        />
      </view>
      <view v-else class="muted">暂无</view>
      <view class="line" style="margin-top: 24rpx">清理照片</view>
      <view class="media-grid" v-if="clearMedias.length">
        <MediaThumb
          v-for="m in clearMedias"
          :key="m.id"
          :path="m.filePath"
          @preview="preview(clearMedias, m.filePath)"
        />
      </view>
      <view v-else class="muted">暂无</view>
    </view>
    <view v-if="canOut" class="card">
      <view class="section">车辆出场</view>
      <view class="line">强凭编号：{{ record.detainNo || '-' }}</view>
      <view class="field-label">出场时间</view>
      <input class="field-input" type="datetime-local" v-model="outTime" />
      <view class="line">经办人：{{ operatorName || '当前账号' }}</view>
      <view class="field-label">出场照片 *</view>
      <view class="line">已选 {{ pendingOutPhotos.length }} 张</view>
      <view class="media-grid" v-if="pendingOutPhotos.length">
        <MediaThumb
          v-for="(item, index) in pendingOutPhotos"
          :key="(item.path || '') + index"
          :path="item.path"
          :name="item.name"
          local
          @preview="previewPending(index)"
        />
      </view>
      <view class="btn-ghost" @click="addPendingOut">拍照或相册</view>
      <view class="btn-ghost" @click="addPendingOutFile">选文件</view>
    </view>
    <view v-if="canOut" class="btn-danger" :class="{ 'btn-disabled': submitting }" @click="onOut">
      {{ submitting ? '出库中…' : '出库' }}
    </view>
    <view v-if="canClear" class="card">
      <view class="section">车辆清理</view>
      <view class="field-label">清理时间</view>
      <input class="field-input" type="datetime-local" v-model="clearTime" />
      <view class="line">经办人：{{ operatorName || '当前账号' }}</view>
      <view class="field-label">清理照片 *</view>
      <view class="line">已选 {{ pendingClearPhotos.length }} 张</view>
      <view class="media-grid" v-if="pendingClearPhotos.length">
        <MediaThumb
          v-for="(item, index) in pendingClearPhotos"
          :key="(item.path || '') + index"
          :path="item.path"
          :name="item.name"
          local
          @preview="previewPendingClear(index)"
        />
      </view>
      <view class="btn-ghost" @click="addPendingClear">拍照或相册</view>
      <view class="btn-ghost" @click="addPendingClearFile">选文件</view>
    </view>
    <view v-if="canClear" class="btn-danger" :class="{ 'btn-disabled': submitting }" @click="onClear">
      {{ submitting ? '清理中…' : '清理' }}
    </view>
    <view v-if="clearBlocked" class="muted center-tip">车辆出库后不能清理</view>
    <view v-if="canDelete" class="btn-ghost delete-btn" :class="{ 'btn-disabled': submitting }" @click="onDelete">删除误入库</view>
  </view>
  <view v-else-if="loading" class="page muted center">加载中…</view>
  <view v-else class="page muted center">
    <view>{{ notFound ? '未找到扣留记录' : (loadError || '加载失败') }}</view>
    <view class="btn-ghost retry" @click="load">重试</view>
  </view>
</template>

<script setup>
import { computed, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { checkOutDetain, clearDetain, deleteDetain, getDetain, listDetainMedia, uploadDetainMedia } from '../../api/detain'
import { getMe } from '../../api/auth'
import { chooseFiles, choosePhotos } from '../../utils/chooseAttachment.js'
import { isImageMedia } from '../../utils/mediaKind.js'
import MediaThumb from '../../components/MediaThumb.vue'
import { getUserState } from '../../stores/user'
import { requirePageAccess } from '../../utils/guard.js'
import { mediaUrl } from '../../utils/request'

const id = ref(null)
const actionMode = ref('')
const record = ref(null)
const medias = ref([])
const submitting = ref(false)
const loading = ref(true)
const loadError = ref('')
const notFound = ref(false)

const perms = ref(getUserState().permissions || [])
const canOut = computed(() => actionMode.value === 'exit' && record.value?.status === 'IN_YARD' && perms.value.includes('detain:out'))
const canClear = computed(() => actionMode.value === 'clear' && record.value?.status === 'IN_YARD' && perms.value.includes('detain:clear'))
const clearBlocked = computed(() => actionMode.value === 'clear' && record.value?.status === 'OUT')
const canDelete = computed(() => !actionMode.value && record.value?.status === 'IN_YARD' && perms.value.includes('detain:delete'))
const sceneMedias = computed(() => medias.value.filter((m) => m.bizType === 'SCENE'))
const parkMedias = computed(() => medias.value.filter((m) => m.bizType === 'PARK'))
const outMedias = computed(() => medias.value.filter((m) => m.bizType === 'OUT'))
const clearMedias = computed(() => medias.value.filter((m) => m.bizType === 'CLEAR'))
const outTime = ref('')
const clearTime = ref('')
const operatorName = ref('')
const pendingOutPhotos = ref([])
const pendingClearPhotos = ref([])

function nowLocal() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`
}

function toApiTime(value) {
  if (!value) return null
  const text = String(value).trim()
  return text.length === 16 ? `${text}:00` : text
}

function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 19)
}

function statusClass(status) {
  return { IN_YARD: 'in', OUT: 'out', CLEARED: 'clear' }[status] || ''
}

function statusText(status) {
  const map = {
    IN_YARD: '未出场',
    OUT: '已出场',
    CLEARED: '已清理'
  }
  return map[status] || status || '-'
}

function mileageText(value) {
  const text = String(value || '').trim()
  if (!text || text === '无' || text === '-') return text === '无' ? '无' : '-'
  return /公里/.test(text) ? text : `${text} 公里`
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
  const urls = list.filter((m) => isImageMedia(m.filePath)).map((m) => mediaUrl(m.filePath))
  if (!urls.length) return
  uni.previewImage({ urls, current: mediaUrl(filePath) })
}

function previewPending(index) {
  const urls = pendingOutPhotos.value.filter((item) => isImageMedia(item.path, item.name)).map((item) => item.path)
  const current = pendingOutPhotos.value[index]?.path
  if (!urls.length || !current) return
  uni.previewImage({ urls, current })
}

function previewPendingClear(index) {
  const urls = pendingClearPhotos.value.filter((item) => isImageMedia(item.path, item.name)).map((item) => item.path)
  const current = pendingClearPhotos.value[index]?.path
  if (!urls.length || !current) return
  uni.previewImage({ urls, current })
}

onLoad((q) => {
  id.value = q.id
  actionMode.value = q.mode === 'exit' || q.mode === 'clear' ? q.mode : ''
  if (actionMode.value === 'exit') uni.setNavigationBarTitle({ title: '车辆出场' })
  if (actionMode.value === 'clear') uni.setNavigationBarTitle({ title: '车辆清理' })
})

onShow(() => {
  perms.value = getUserState().permissions || []
  if (!requirePageAccess('parking')) return
  outTime.value = nowLocal()
  clearTime.value = nowLocal()
  loadOperator()
  load()
})

async function loadOperator() {
  try {
    const res = await getMe()
    const data = res.data || {}
    operatorName.value = data.realName || data.username || ''
  } catch (_) {
    operatorName.value = getUserState().username || ''
  }
}

async function load() {
  loading.value = true
  loadError.value = ''
  notFound.value = false
  record.value = null
  medias.value = []
  if (!id.value) {
    notFound.value = true
    loading.value = false
    return
  }
  try {
    const res = await getDetain(id.value)
    record.value = res.data || null
    if (!record.value) notFound.value = true
    else {
      try {
        const mediaRes = await listDetainMedia(id.value)
        medias.value = mediaRes.data || []
      } catch (_) {
        medias.value = []
      }
    }
  } catch (e) {
    record.value = null
    const msg = (e && e.message) || ''
    if (/404|不存在|未找到/.test(msg)) {
      notFound.value = true
    } else {
      loadError.value = msg || '加载失败'
    }
  } finally {
    loading.value = false
  }
}

function onOut() {
  if (!canOut.value || submitting.value) return
  if (!pendingOutPhotos.value.length && !outMedias.value.length) {
    uni.showToast({ title: '请上传出场照片', icon: 'none' })
    return
  }
  uni.showModal({
    title: '确认出库？',
    content: record.value?.plateNo ? `将「${record.value.plateNo}」出库` : '',
    success: async (r) => {
      if (!r.confirm) return
      submitting.value = true
      try {
        for (const item of pendingOutPhotos.value) {
          await uploadDetainMedia(id.value, item, 'OUT')
        }
        pendingOutPhotos.value = []
        await checkOutDetain(id.value, { outTime: toApiTime(outTime.value) })
        uni.navigateBack()
      } catch (_) {
        await load()
      } finally {
        submitting.value = false
      }
    }
  })
}

function onClear() {
  if (submitting.value) return
  if (record.value?.status === 'OUT') {
    uni.showToast({ title: '车辆出库后不能清理', icon: 'none' })
    return
  }
  if (!canClear.value) return
  if (!pendingClearPhotos.value.length && !clearMedias.value.length) {
    uni.showToast({ title: '请上传清理照片', icon: 'none' })
    return
  }
  uni.showModal({
    title: '确认清理？',
    content: '清理后不能再编辑，也不能再出库。',
    success: async (r) => {
      if (!r.confirm) return
      submitting.value = true
      try {
        for (const item of pendingClearPhotos.value) {
          await uploadDetainMedia(id.value, item, 'CLEAR')
        }
        pendingClearPhotos.value = []
        await clearDetain(id.value, { clearedAt: toApiTime(clearTime.value) })
        uni.navigateBack()
      } catch (_) {
        await load()
      } finally {
        submitting.value = false
      }
    }
  })
}

function onDelete() {
  if (!canDelete.value || submitting.value) return
  uni.showModal({
    title: '删除这条未出场记录？',
    content: '只用于录错。已出场的记录不能删。',
    success: async (r) => {
      if (!r.confirm) return
      submitting.value = true
      try {
        await deleteDetain(id.value)
        uni.navigateBack()
      } catch (_) {
        submitting.value = false
      }
    }
  })
}

async function addPendingOut() {
  try {
    const items = await choosePhotos({ count: 3 })
    pendingOutPhotos.value = pendingOutPhotos.value.concat(items || [])
  } catch (_) {}
}

async function addPendingOutFile() {
  try {
    const items = await chooseFiles({ count: 3 })
    pendingOutPhotos.value = pendingOutPhotos.value.concat(items || [])
  } catch (_) {}
}

async function addPendingClear() {
  try {
    const items = await choosePhotos({ count: 3 })
    pendingClearPhotos.value = pendingClearPhotos.value.concat(items || [])
  } catch (_) {}
}

async function addPendingClearFile() {
  try {
    const items = await chooseFiles({ count: 3 })
    pendingClearPhotos.value = pendingClearPhotos.value.concat(items || [])
  } catch (_) {}
}
</script>

<style scoped>
.row-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8rpx;
}
.plate-line {
  font-size: 40rpx;
  font-weight: 600;
}
.pill {
  font-size: 22rpx;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: #f0f0f0;
  color: #666;
}
.pill.in { color: #2979ff; background: #e8f1ff; }
.pill.out { color: #1f8a4c; background: #e7f6ee; }
.pill.clear { color: #888; background: #f2f3f5; }
.section {
  font-size: 26rpx;
  font-weight: 600;
  color: #888;
  margin-bottom: 4rpx;
}
.kv {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 24rpx;
  padding: 16rpx 0;
  border-bottom: 1px solid #f3f4f6;
}
.kv:last-child {
  border-bottom: none;
  padding-bottom: 0;
}
.k {
  flex: none;
  color: #888;
  font-size: 26rpx;
}
.v {
  color: #222;
  font-size: 28rpx;
  text-align: right;
  word-break: break-all;
}
.line {
  margin-top: 12rpx;
  font-size: 28rpx;
  line-height: 1.5;
}
.center {
  text-align: center;
  padding: 80rpx 0;
}
.center-tip {
  text-align: center;
  padding: 24rpx 0;
}
.retry {
  margin-top: 24rpx;
}
.delete-btn {
  margin-top: 8rpx;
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
