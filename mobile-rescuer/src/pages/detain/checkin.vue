<template>
  <view class="page">
    <view class="card">
      <view class="hint">车牌留空按无牌保存。</view>
      <view class="section">车辆信息</view>
      <view class="field">
        <view class="field-label">扣押编码（强凭编码） *</view>
        <input class="field-input" v-model="form.detainNo" placeholder="请填写强制扣押凭证编码" />
      </view>
      <view class="field">
        <view class="field-label">车牌号码</view>
        <input class="field-input" v-model="form.plateNo" placeholder="请填写车牌号码(无牌留空)" />
      </view>
      <view class="field">
        <view class="field-label">厂牌型号</view>
        <BrandPicker v-model="form.brandModel" :brands="brands" placeholder="请选择或填写厂牌型号" />
      </view>
      <view class="field">
        <view class="field-label">车辆类型 *</view>
        <picker mode="selector" :range="typeNames" @change="onPick('vehicleType', typeNames, $event)">
          <view class="field-input picker-value" :class="{ placeholder: !form.vehicleType }">{{ form.vehicleType || '请选择车辆类型' }}</view>
        </picker>
      </view>
      <view class="field">
        <view class="field-label">车辆颜色 *</view>
        <picker mode="selector" :range="colorNames" @change="onPick('vehicleColor', colorNames, $event)">
          <view class="field-input picker-value" :class="{ placeholder: !form.vehicleColor }">{{ form.vehicleColor || '请选择车辆颜色' }}</view>
        </picker>
      </view>
      <view class="field">
        <view class="field-label">行驶里程</view>
        <input class="field-input" v-model="form.mileage" placeholder="请填写行驶里程，单位公里" />
      </view>
      <view class="field">
        <view class="field-label">重要装备</view>
        <input class="field-input" v-model="form.importantEquipment" placeholder="无" />
      </view>
      <view class="field">
        <view class="field-label">有无钥匙</view>
        <view class="radios">
          <view class="radio" :class="{ on: form.hasKey === 'YES' }" @click="form.hasKey = 'YES'">有</view>
          <view class="radio" :class="{ on: form.hasKey === 'NO' }" @click="form.hasKey = 'NO'">无</view>
        </view>
      </view>
      <view class="section">施救信息</view>
      <view class="field">
        <view class="field-label">扣押部门 *</view>
        <picker mode="selector" :range="deptNames" :disabled="!deptNames.length" @change="onDeptPick">
          <view class="field-input picker-value" :class="{ placeholder: !form.detainDept }">
            {{ form.detainDept || (deptNames.length ? '请选择扣押部门' : '暂无配置') }}
          </view>
        </picker>
      </view>
      <view class="field">
        <view class="field-label">施救人员</view>
        <view class="field-input readonly">{{ form.rescuerName || '当前登录人' }}</view>
      </view>
      <view class="field">
        <view class="field-label">施救原因</view>
        <picker mode="selector" :range="reasonLabels" @change="onReasonPick">
          <view class="field-input">{{ reasonLabel }}</view>
        </picker>
      </view>
      <view class="field">
        <view class="field-label">施救方式 *</view>
        <picker mode="selector" :range="methodNames" @change="onPick('rescueMethod', methodNames, $event)">
          <view class="field-input picker-value" :class="{ placeholder: !form.rescueMethod }">{{ form.rescueMethod || '请选择施救方式' }}</view>
        </picker>
      </view>
      <view class="field">
        <view class="field-label">施救时间</view>
        <view class="time-row">
          <picker mode="date" :value="rescueDate" @change="onRescueDate">
            <view class="field-input picker-value">{{ rescueDate || '选择日期' }}</view>
          </picker>
          <picker mode="time" :value="rescueClock" @change="onRescueClock">
            <view class="field-input picker-value">{{ rescueClock || '选择时间' }}</view>
          </picker>
        </view>
      </view>
      <view class="field">
        <view class="field-label">施救地点 *</view>
        <view class="loc-row">
          <input class="field-input grow" v-model="form.rescueAddress" placeholder="请填写施救地点" />
          <view class="loc-btn" :class="{ 'btn-disabled': locating }" @click.stop="fillLocation">{{ locating ? '定位中' : '定位' }}</view>
        </view>
      </view>
      <view class="field">
        <view class="field-label">现场照片 {{ scenePhotos.length }} 张</view>
        <view class="media-grid">
          <view v-for="(p, i) in scenePhotos" :key="'s' + i" class="thumb-wrap">
            <image class="thumb" :src="p" mode="aspectFill" @click="previewLocal(scenePhotos, i)" />
            <view class="thumb-del" @click.stop="removePhoto('scene', i)">×</view>
          </view>
          <view class="thumb add" @click="addPhoto('scene')">拍照或相册</view>
        </view>
      </view>
      <view class="section">停放信息</view>
      <view class="field">
        <view class="field-label">入场编号</view>
        <view class="field-input readonly">{{ form.entryNo || '生成中…' }}</view>
      </view>
      <view class="field">
        <view class="field-label">停放场地 *</view>
        <picker mode="selector" :range="lotNames" :disabled="!lotNames.length" @change="onLotPick">
          <view class="field-input picker-value" :class="{ placeholder: !lotLabel }">
            {{ lotLabel || (lotNames.length ? '请选择停车场' : '暂无启用停车场') }}
          </view>
        </picker>
      </view>
      <view class="field">
        <view class="field-label">停放区域 *</view>
        <picker mode="selector" :range="areaNames" :disabled="!areaNames.length" @change="onAreaPick">
          <view class="field-input picker-value" :class="{ placeholder: !areaLabel }">
            {{ areaLabel || (form.parkingLotId ? (areaNames.length ? '请选择停放区域' : '该场暂无区域') : '请先选择停车场') }}
          </view>
        </picker>
      </view>
      <view class="field">
        <view class="field-label">车位编号</view>
        <input class="field-input" v-model="form.stallNo" placeholder="请填写车位编号" />
      </view>
      <view class="field">
        <view class="field-label">入场照片 {{ parkPhotos.length }} 张</view>
        <view class="media-grid">
          <view v-for="(p, i) in parkPhotos" :key="'p' + i" class="thumb-wrap">
            <image class="thumb" :src="p" mode="aspectFill" @click="previewLocal(parkPhotos, i)" />
            <view class="thumb-del" @click.stop="removePhoto('park', i)">×</view>
          </view>
          <view class="thumb add" @click="addPhoto('park')">拍照或相册</view>
        </view>
      </view>
      <view class="field">
        <view class="field-label">备注</view>
        <textarea class="field-input area" v-model="form.remark" placeholder="请输入备注" />
      </view>
    </view>
    <view class="btn-primary" :class="{ 'btn-disabled': submitting }" @click="onSubmit">
      {{ submitting ? '提交中…' : '提交入库' }}
    </view>
  </view>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { allocateEntryNo, checkInDetain, uploadDetainMedia } from '../../api/detain'
import { getMe } from '../../api/auth'
import { listParkingAreas, listParkings } from '../../api/parking'
import { listLegacyDetainOptions } from '../../api/rescuer'
import BrandPicker from '../../components/BrandPicker.vue'
import { chooseImage } from '../../utils/chooseImage.js'
import { hasAmapKey, loadAmap } from '../../utils/amap.js'
import { getCurrentFix } from '../../utils/locateCurrent.js'
import { missingCheckinField } from '../../utils/checkinRequired.js'
import { getUserState } from '../../stores/user'
import { requirePageAccess } from '../../utils/guard.js'

const submitting = ref(false)
const locating = ref(false)
const prepared = ref(false)
const rescueDate = ref('')
const rescueClock = ref('')
const lots = ref([])
const areas = ref([])
const deptNames = ref([])
const typeNames = ref([])
const colorNames = ref([])
const methodNames = ref([])
const brands = ref([])
const scenePhotos = ref([])
const parkPhotos = ref([])
const reasonLabels = ['未填', '事故', '违法', '救援']
const reasonValues = ['', 'ACCIDENT', 'ILLEGAL', 'RESCUE']
const form = reactive({
  detainNo: '',
  plateNo: '',
  brandModel: '',
  vehicleType: '',
  vehicleColor: '',
  mileage: '',
  importantEquipment: '无',
  hasKey: '',
  entryNo: '',
  parkingLotId: '',
  parkingAreaId: '',
  stallNo: '',
  detainDept: '',
  rescuerName: '',
  rescueReason: '',
  rescueMethod: '',
  rescueAddress: '',
  remark: ''
})
const reasonLabel = computed(() => reasonLabels[Math.max(0, reasonValues.indexOf(form.rescueReason))])

const enabledLots = computed(() => lots.value.filter((lot) => lot.status === 'ENABLED'))
const lotNames = computed(() => enabledLots.value.map((lot) => lot.name))
const areaNames = computed(() => areas.value.map((area) => area.name))
const lotLabel = computed(() => enabledLots.value.find((lot) => String(lot.id) === form.parkingLotId)?.name || '')
const areaLabel = computed(() => areas.value.find((area) => String(area.id) === form.parkingAreaId)?.name || '')

onShow(() => {
  if (!requirePageAccess('parking')) return
  const perms = getUserState().permissions || []
  if (!perms.includes('detain:add')) {
    uni.showToast({ title: '没有入库权限', icon: 'none' })
    setTimeout(() => uni.navigateBack(), 600)
    return
  }
  prepareForm()
  loadOptions()
})

function nowParts() {
  const now = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return {
    date: `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`,
    clock: `${pad(now.getHours())}:${pad(now.getMinutes())}`
  }
}

async function prepareForm() {
  if (prepared.value) return
  const now = nowParts()
  rescueDate.value = now.date
  rescueClock.value = now.clock
  try {
    const [me, no] = await Promise.all([getMe(), allocateEntryNo()])
    const profile = me.data || {}
    form.rescuerName = profile.realName || profile.username || ''
    form.entryNo = no.data?.entryNo || ''
    prepared.value = true
  } catch (err) {
    if (!form.entryNo) {
      uni.showToast({ title: '入场编号生成失败', icon: 'none' })
    }
  }
}

function onRescueDate(e) {
  rescueDate.value = e.detail.value
}

function onRescueClock(e) {
  rescueClock.value = e.detail.value
}

function rescueTimeValue() {
  if (!rescueDate.value || !rescueClock.value) return null
  const clock = rescueClock.value.length === 5 ? `${rescueClock.value}:00` : rescueClock.value
  return `${rescueDate.value}T${clock}`
}

async function fillLocation() {
  if (locating.value) return
  locating.value = true
  try {
    const fix = await getCurrentFix()
    if (fix.address) {
      form.rescueAddress = fix.address
    } else {
      await writeLocation(fix.longitude, fix.latitude)
    }
  } catch (_) {
    uni.showToast({ title: '定位失败，请手填施救地点', icon: 'none' })
  } finally {
    locating.value = false
  }
}

async function writeLocation(lng, lat) {
  const fallback = `${lat.toFixed(6)},${lng.toFixed(6)}`
  if (!hasAmapKey()) {
    form.rescueAddress = fallback
    return
  }
  try {
    const AMap = await loadAmap()
    const address = await new Promise((resolve) => {
      AMap.plugin('AMap.Geocoder', () => {
        const geocoder = new AMap.Geocoder()
        geocoder.getAddress([lng, lat], (status, result) => {
          const text = status === 'complete' ? result?.regeocode?.formattedAddress : ''
          resolve(text || fallback)
        })
      })
    })
    form.rescueAddress = address
  } catch (_) {
    form.rescueAddress = fallback
  }
}

async function loadOptions() {
  try {
    const [lotRes, legacyRes] = await Promise.all([
      listParkings({ page: 1, size: 100 }),
      listLegacyDetainOptions()
    ])
    const legacy = legacyRes.data || {}
    lots.value = lotRes.data?.list || []
    deptNames.value = legacy.depts || []
    typeNames.value = legacy.types || []
    colorNames.value = legacy.colors || []
    methodNames.value = legacy.methods || []
    brands.value = legacy.brands || []
  } catch (_) {
    lots.value = []
    deptNames.value = []
  }
}

async function onLotPick(e) {
  const lot = enabledLots.value[Number(e.detail.value)]
  form.parkingLotId = lot ? String(lot.id) : ''
  form.parkingAreaId = ''
  areas.value = []
  if (!form.parkingLotId) return
  try {
    const res = await listParkingAreas(form.parkingLotId)
    const rank = ['一大队', '二大队', '三大队', '八大队', '大型车区域']
    areas.value = (res.data || [])
      .filter((area) => area.status !== 'DISABLED')
      .sort((a, b) => {
        const ia = rank.indexOf(a.name)
        const ib = rank.indexOf(b.name)
        return (ia < 0 ? 99 : ia) - (ib < 0 ? 99 : ib)
      })
  } catch (_) {
    areas.value = []
  }
}

function onAreaPick(e) {
  const area = areas.value[Number(e.detail.value)]
  form.parkingAreaId = area ? String(area.id) : ''
}

function onPick(field, list, e) {
  form[field] = list[Number(e.detail.value)] || ''
}

function onReasonPick(e) {
  form.rescueReason = reasonValues[Number(e.detail.value)] || ''
}

function onDeptPick(e) {
  form.detainDept = deptNames.value[Number(e.detail.value)] || ''
}

async function addPhoto(kind) {
  try {
    const paths = await chooseImage({ count: 3 })
    const target = kind === 'scene' ? scenePhotos : parkPhotos
    target.value = target.value.concat(paths || [])
  } catch (_) {}
}

function removePhoto(kind, index) {
  const target = kind === 'scene' ? scenePhotos : parkPhotos
  target.value = target.value.filter((_, i) => i !== index)
}

function previewLocal(list, index) {
  if (!list.length) return
  uni.previewImage({ urls: list, current: list[index] })
}

async function onSubmit() {
  if (submitting.value) return
  const detainNo = form.detainNo.trim()
  const plateNo = form.plateNo.trim() || '无'
  const missing = missingCheckinField(form)
  if (missing) {
    uni.showToast({ title: missing, icon: 'none' })
    return
  }
  submitting.value = true
  try {
    if (!form.entryNo) {
      uni.showToast({ title: '入场编号尚未生成', icon: 'none' })
      submitting.value = false
      return
    }
    const res = await checkInDetain({
      detainNo,
      entryNo: form.entryNo,
      plateNo,
      brandModel: form.brandModel.trim() || null,
      vehicleType: form.vehicleType || null,
      vehicleColor: form.vehicleColor || null,
      mileage: form.mileage.trim() || null,
      importantEquipment: form.importantEquipment.trim() || null,
      hasKey: form.hasKey || null,
      parkingLotId: Number(form.parkingLotId),
      parkingAreaId: form.parkingAreaId ? Number(form.parkingAreaId) : null,
      stallNo: form.stallNo.trim() || null,
      detainDept: form.detainDept || null,
      rescuerName: form.rescuerName || null,
      rescueReason: form.rescueReason || null,
      rescueMethod: form.rescueMethod || null,
      rescueTime: rescueTimeValue(),
      rescueAddress: form.rescueAddress.trim() || null,
      remark: form.remark.trim() || null,
      dispatchOrderId: null
    })
    const id = res.data?.id
    if (id) {
      for (const path of scenePhotos.value) {
        await uploadDetainMedia(id, path, 'SCENE')
      }
      for (const path of parkPhotos.value) {
        await uploadDetainMedia(id, path, 'PARK')
      }
    }
    uni.showToast({ title: '已入库', icon: 'success' })
    setTimeout(() => {
      if (id) {
        uni.redirectTo({ url: `/pages/detain/detail?id=${id}` })
      } else {
        uni.navigateBack()
      }
    }, 400)
  } catch (_) {
    submitting.value = false
  }
}
</script>

<style scoped>
.hint {
  margin-bottom: 20rpx;
  color: #666;
  font-size: 26rpx;
  line-height: 1.5;
}
.field {
  margin-bottom: 20rpx;
}
.area {
  min-height: 140rpx;
}
.placeholder {
  color: #999;
}
.section {
  margin: 28rpx 0 16rpx;
  font-size: 30rpx;
  font-weight: 600;
}
.radios {
  display: flex;
  gap: 24rpx;
}
.radio {
  padding: 12rpx 28rpx;
  border-radius: 8rpx;
  border: 1px solid #ddd;
  color: #666;
  font-size: 28rpx;
}
.radio.on {
  border-color: #2979ff;
  color: #2979ff;
  background: #e8f0ff;
}
.readonly {
  color: #333;
  background: #eef0f3;
}
.time-row,
.loc-row {
  display: flex;
  gap: 12rpx;
  align-items: center;
}
.time-row picker,
.loc-row .grow {
  flex: 1;
  width: auto;
  min-width: 0;
}
.loc-btn {
  position: relative;
  z-index: 2;
  flex: none;
  background: #2979ff;
  color: #fff;
  border-radius: 12rpx;
  padding: 22rpx 24rpx;
  font-size: 28rpx;
}
.media-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
}
.thumb-wrap {
  position: relative;
  width: 160rpx;
  height: 160rpx;
}
.thumb {
  width: 160rpx;
  height: 160rpx;
  border-radius: 12rpx;
  background: #f0f3f8;
}
.thumb.add {
  display: flex;
  align-items: center;
  justify-content: center;
  color: #2979ff;
  font-size: 24rpx;
  border: 1px dashed #2979ff;
  background: #f5f9ff;
  box-sizing: border-box;
}
.thumb-del {
  position: absolute;
  top: 6rpx;
  right: 6rpx;
  width: 40rpx;
  height: 40rpx;
  line-height: 36rpx;
  text-align: center;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.55);
  color: #fff;
  font-size: 28rpx;
}
</style>
