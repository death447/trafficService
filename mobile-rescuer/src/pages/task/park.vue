<template>
  <view class="page page-submit">
    <view v-if="detains.length" class="card">
      <view class="section-title">本工单入库记录（{{ detains.length }} 条）</view>
      <view
        v-for="d in detains"
        :key="'rec-' + d.id"
        class="record-item"
        @click="goRecordDetail(d)"
      >
        <view class="record-head">
          <text class="record-plate">{{ d.plateNo || '-' }}</text>
          <text class="record-status" :class="{ 'record-status-muted': d.status !== 'IN_YARD' }">
            {{ detainStatusText(d.status) }}
          </text>
        </view>
        <view class="line">扣押编号：{{ d.detainNo || '-' }}</view>
        <view class="line" v-if="d.entryNo">入场编号：{{ d.entryNo }}</view>
        <view class="line">停放：{{ recordParkText(d) }}</view>
        <view class="line">入库时间：{{ formatTime(d.inTime) }}</view>
        <view class="line" v-if="d.outTime">出库时间：{{ formatTime(d.outTime) }}</view>
        <view class="line record-more">查看明细 / 编辑 ›</view>
      </view>
    </view>

    <view v-if="!isEdit && switchableVehicles.length" class="card">
      <view class="section-title">继续登记其他事故车</view>
      <view
        v-for="v in switchableVehicles"
        :key="'switch-' + v.id"
        class="switch-row"
        @click="selectVehicle(v)"
      >
        <text class="switch-plate">{{ v.plateNo || '未填写车牌' }}</text>
        <text class="switch-sub">{{ v.vehicleTypeName || '未选车型' }} · 去登记 ›</text>
      </view>
    </view>

    <view v-if="!isEdit && !canRegister" class="card">
      <view class="section-title">
        {{ !hasAccidentVehicles
          ? '请先补录事故车牌'
          : existing && accidentVehicles.length
            ? '该车辆已入库'
            : '本工单已无可登记的事故车' }}
      </view>
      <view class="line muted">
        {{ !hasAccidentVehicles
          ? '入库前需要事故车牌，并且由你认领。请先在任务详情补录车牌、签到并认领。'
          : existing && accidentVehicles.length
            ? `车牌 ${existing.plateNo || '-'} 已有未出场记录，同一辆车不能重复入库；请在「继续登记其他事故车」里切换。`
            : '本工单你负责的事故车都已入库或已拖离；如需继续登记，请先在任务详情认领事故车。' }}
      </view>
      <view class="btn-ghost" style="margin-top: 24rpx" @click="goBack">返回</view>
    </view>

    <view v-else>
      <view class="stepper">
        <view class="step" :class="{ done: step > 1, current: step === 1 }">
          <view class="dot">{{ step > 1 ? '✓' : '1' }}</view>
          <text class="step-title">车辆信息</text>
          <text class="step-sub">待录入</text>
        </view>
        <view class="bar" :class="{ on: step > 1 }" />
        <view class="step" :class="{ done: step > 2, current: step === 2 }">
          <view class="dot">{{ step > 2 ? '✓' : '2' }}</view>
          <text class="step-title">施救信息</text>
          <text class="step-sub">待录入</text>
        </view>
        <view class="bar" :class="{ on: step > 2 }" />
        <view class="step" :class="{ current: step === 3 }">
          <view class="dot">3</view>
          <text class="step-title">停放信息</text>
          <text class="step-sub">待录入</text>
        </view>
      </view>

      <view v-show="step === 1" class="card">
        <view v-if="isEdit" class="edit-banner">正在修改入库登记，扣押编码与入场编号不可变更</view>
        <view class="field">
          <view class="field-label">扣押编码 *</view>
          <input
            class="field-input"
            v-model="form.detainNo"
            :disabled="isEdit"
            placeholder="请填写强制扣押凭证编码"
          />
        </view>
        <view class="field">
          <view class="field-label">车牌号码 *</view>
          <view class="plate-row">
            <input
              class="field-input plate-input"
              v-model="form.plateNo"
              :disabled="isEdit"
              placeholder="请填写车牌号码"
            />
            <view
              v-if="!isEdit"
              class="plate-kb"
              @click="plateKeyboardVisible = true"
            >车牌键盘</view>
            <text
              v-if="!isEdit && accidentVehicles.length > 1"
              class="link"
              @click="vehiclePickerVisible = true"
            >选择事故车</text>
          </view>
          <view v-if="accidentVehicles.length" class="hint">
            工单事故车：{{ accidentPlates }}
          </view>
          <view v-else-if="!isEdit" class="hint">请先在任务详情认领事故车</view>
        </view>
        <view class="field">
          <view class="field-label">车辆类型 *</view>
          <picker mode="selector" :range="typeNames" @change="onTypePick">
            <view class="field-input picker-value" :class="{ placeholder: !form.vehicleType }">
              {{ form.vehicleType || '请选择车辆类型' }}
            </view>
          </picker>
        </view>
        <view class="field">
          <view class="field-label">车辆颜色</view>
          <picker mode="selector" :range="colorNames" @change="onColorPick">
            <view class="field-input picker-value" :class="{ placeholder: !form.vehicleColor }">
              {{ form.vehicleColor || '请选择车辆颜色' }}
            </view>
          </picker>
        </view>
        <view class="field">
          <view class="field-label">车辆保护 *</view>
          <view class="radios">
            <view class="radio" :class="{ on: form.importantEquipment === '是' }" @click="form.importantEquipment = '是'">是</view>
            <view class="radio" :class="{ on: form.importantEquipment === '否' }" @click="form.importantEquipment = '否'">否</view>
          </view>
        </view>
        <view class="field">
          <view class="field-label">有无钥匙 *</view>
          <view class="radios">
            <view class="radio" :class="{ on: form.hasKey === 'YES' }" @click="form.hasKey = 'YES'">有</view>
            <view class="radio" :class="{ on: form.hasKey === 'NO' }" @click="form.hasKey = 'NO'">无</view>
          </view>
        </view>
        <view class="field">
          <view class="field-label">钥匙编号</view>
          <input class="field-input" v-model="form.keyNo" placeholder="钥匙柜格号，可不填" />
        </view>
      </view>

      <view v-show="step === 2" class="card">
        <view class="field">
          <view class="field-label">扣押部门 *</view>
          <picker
            mode="selector"
            :range="detainDeptNames"
            :value="detainDeptIndex"
            :disabled="!detainDeptNames.length"
            @change="onDetainDeptPick"
          >
            <view class="field-input picker-value" :class="{ placeholder: !form.detainDept }">
              {{ form.detainDept || (detainDeptNames.length ? '请选择扣押部门' : '暂无配置') }}
            </view>
          </picker>
        </view>
        <view class="field">
          <view class="field-label">施救人员</view>
          <view class="field-input picker-value">{{ form.rescuerName || '当前账号' }}</view>
        </view>
        <view class="field">
          <view class="field-label">施救原因</view>
          <view class="radios">
            <view
              v-for="r in reasons"
              :key="r.value"
              class="radio"
              :class="{ on: form.rescueReason === r.value }"
              @click="form.rescueReason = r.value"
            >{{ r.label }}</view>
          </view>
        </view>
        <view class="field">
          <view class="field-label">施救方式 *</view>
          <picker
            mode="selector"
            :range="rescueMethodNames"
            :value="rescueMethodIndex"
            :disabled="!rescueMethodNames.length"
            @change="onRescueMethodPick"
          >
            <view class="field-input picker-value" :class="{ placeholder: !form.rescueMethod }">
              {{ form.rescueMethod || (rescueMethodNames.length ? '请选择施救方式' : '暂无配置') }}
            </view>
          </picker>
        </view>
        <view class="field">
          <view class="field-label">施救时间</view>
          <input class="field-input" v-model="form.rescueTime" placeholder="yyyy-MM-dd HH:mm:ss" />
        </view>
        <view class="field">
          <view class="field-label">施救地点 *</view>
          <view class="loc-row">
            <input class="field-input loc-input" v-model="form.rescueAddress" placeholder="请填写施救地址" />
            <view class="loc-btn" @click="fillLocation">定位</view>
          </view>
        </view>
        <view class="field">
          <view class="field-label">现场照片</view>
          <view class="media-grid">
            <MediaThumb
              v-for="(m, i) in damagePhotos"
              :key="(m && m.id) || 'd' + i"
              :path="m.filePath"
              @preview="previewServer(i)"
            />
            <view class="thumb add" @click="pickScenePhoto">拍照或相册</view>
            <view class="thumb add" @click="pickSceneFile">选文件</view>
          </view>
          <view class="hint">现场照片同时用于工单现场采集，入库后将复制为扣车现场照片</view>
        </view>
      </view>

      <view v-show="step === 3" class="card">
        <view class="field">
          <view class="field-label">停放场地 *</view>
          <picker
            mode="selector"
            :range="lotNames"
            :value="lotIndex"
            :disabled="!lots.length"
            @change="onLotChange"
          >
            <view class="field-input picker-value" :class="{ placeholder: !selectedLotName }">
              {{ selectedLotName || '请选择停车场' }}
            </view>
          </picker>
        </view>
        <view class="field">
          <view class="field-label">停放区域 *</view>
          <picker
            mode="selector"
            :range="areaNames"
            :value="areaIndex"
            :disabled="!areas.length"
            @change="onAreaChange"
          >
            <view class="field-input picker-value" :class="{ placeholder: !selectedAreaName }">
              {{ selectedAreaName || (areas.length ? '请选择停放区域' : '暂无区域') }}
            </view>
          </picker>
        </view>
        <view class="field">
          <view class="field-label">车位编号</view>
          <input class="field-input" v-model="form.stallNo" placeholder="请填写车位编号" />
        </view>
        <view class="field">
          <view class="field-label">原区域</view>
          <input class="field-input" v-model="form.sourceArea" placeholder="如三大队，可不填" />
        </view>
        <view class="field">
          <view class="field-label">入场照片</view>
          <view class="media-grid">
            <MediaThumb
              v-for="m in existingParkPhotos"
              :key="'ep' + m.id"
              :path="m.filePath"
              @preview="previewServerList(existingParkPhotos, m.filePath)"
            />
            <MediaThumb
              v-for="(p, i) in parkPhotos"
              :key="'p' + i"
              :path="p.path"
              :name="p.name"
              local
              @preview="previewLocal(parkPhotos, i)"
            />
            <view class="thumb add" @click="pickParkPhoto">拍照或相册</view>
            <view class="thumb add" @click="pickParkFile">选文件</view>
          </view>
        </view>
        <view class="field">
          <view class="field-label">停放位置说明 / 备注</view>
          <textarea class="field-input area" v-model="form.remark" placeholder="入库备注" />
        </view>
      </view>

      <view class="btn-primary" :class="{ 'btn-disabled': submitting }" @click="onPrimary">
        {{ primaryLabel }}
      </view>
    </view>

    <view v-if="vehiclePickerVisible" class="picker-mask" @click.self="vehiclePickerVisible = false">
      <view class="picker-sheet" @click.stop>
        <view class="picker-title">选择事故车辆</view>
        <view
          v-for="v in accidentVehicles"
          :key="v.id"
          class="picker-item"
          @click="selectVehicle(v)"
        >
          <text>{{ v.plateNo }}</text>
          <text class="picker-sub">{{ v.vehicleTypeName || '—' }}</text>
        </view>
        <view class="picker-cancel" @click="vehiclePickerVisible = false">取消</view>
      </view>
    </view>
    <PlateKeyboard v-model="form.plateNo" :visible="plateKeyboardVisible" @close="plateKeyboardVisible = false" />
  </view>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import {
  getTask,
  listMedia,
  uploadMedia,
  listRescuerParkingLots,
  listRescuerParkingAreas,
  detainInTask,
  getTaskEntryNo,
  uploadDetainPhoto,
  listLegacyDetainOptions,
  getDetainDetail,
  listDetainMedia,
  updateDetainInfo
} from '../../api/rescuer'
import { getMe } from '../../api/auth'
import { mediaUrl } from '../../utils/request'
import { requirePageAccess } from '../../utils/guard.js'
import { chooseFiles, choosePhotos } from '../../utils/chooseAttachment.js'
import { isImageMedia } from '../../utils/mediaKind.js'
import MediaThumb from '../../components/MediaThumb.vue'
import PlateKeyboard from '../../components/PlateKeyboard.vue'
import { getCurrentFix } from '../../utils/locateCurrent.js'
import { missingCheckinField } from '../../utils/checkinRequired.js'

const reasons = [
  { label: '事故', value: 'ACCIDENT' },
  { label: '违法', value: 'ILLEGAL' },
  { label: '救援', value: 'RESCUE' }
]
const typeNames = ref([])
const colorNames = ref([])

const id = ref(null)
const detainId = ref(null)
const editRecord = ref(null)
const existingParkPhotos = ref([])
const accidentVehicles = ref([])
const detains = ref([])
const hasAccidentVehicles = ref(false)
const selectedVehicle = ref(null)
const step = ref(1)
const entryNo = ref('')
const lots = ref([])
const areas = ref([])
const detainDepts = ref([])
const rescueMethods = ref([])
const damagePhotos = ref([])
const parkPhotos = ref([])
const plateKeyboardVisible = ref(false)
const submitting = ref(false)
const vehiclePickerVisible = ref(false)

const form = reactive({
  detainNo: '',
  plateNo: '',
  brandModel: '',
  vehicleType: '',
  vehicleColor: '',
  mileage: '',
  importantEquipment: '',
  hasKey: '',
  keyNo: '',
  sourceArea: '',
  detainDept: '',
  rescuerName: '',
  rescueReason: 'ACCIDENT',
  rescueMethod: '',
  rescueTime: formatNow(),
  rescueAddress: '',
  parkingLotId: '',
  parkingAreaId: '',
  stallNo: '',
  remark: ''
})

const accidentPlates = computed(() =>
  accidentVehicles.value.map((v) => v.plateNo).filter(Boolean).join('、')
)

function normPlate(value) {
  return String(value || '').replace(/\s/g, '').toUpperCase()
}

/**
 * 本页要登记的那辆车是否已经在库。
 * 必须按「当前车辆」判断：整单只要有在库记录就锁页，会让第二辆事故车无法登记。
 */
const existing = computed(() => {
  const inYard = (detains.value || []).filter((d) => d && d.status === 'IN_YARD')
  if (!inYard.length) return null
  const plate = currentVehiclePlate()
  return plate ? inYard.find((d) => normPlate(d.plateNo) === plate) || null : null
})

/** 当前正在登记的车辆车牌：优先取已选车辆，避免手输车牌时页面突然切成「已入库」。 */
function currentVehiclePlate() {
  if (selectedVehicle.value) return normPlate(selectedVehicle.value.plateNo)
  if (accidentVehicles.value.length === 1) return normPlate(accidentVehicles.value[0].plateNo)
  return normPlate(form.plateNo)
}

/** 还能继续登记的事故车：既没入库、也不是当前选中的那辆。 */
const switchableVehicles = computed(() => {
  const plate = currentVehiclePlate()
  const inYardPlates = new Set(
    (detains.value || [])
      .filter((d) => d && d.status === 'IN_YARD')
      .map((d) => normPlate(d.plateNo))
  )
  return accidentVehicles.value.filter((v) => {
    const p = normPlate(v.plateNo)
    return p !== plate && !inYardPlates.has(p)
  })
})

/** 是否可以展示录入表单：当前车辆没入库，且有我认领、尚未终态的事故车。 */
const canRegister = computed(
  () => !existing.value && accidentVehicles.value.length > 0
)
const lotNames = computed(() => lots.value.map((lot) => lot.name || `停车场#${lot.id}`))
const lotIndex = computed(() => {
  const idx = lots.value.findIndex((lot) => String(lot.id) === String(form.parkingLotId))
  return idx < 0 ? 0 : idx
})
const selectedLotName = computed(() => {
  const lot = lots.value.find((row) => String(row.id) === String(form.parkingLotId))
  return lot ? (lot.name || `停车场#${lot.id}`) : ''
})
const existingLotName = computed(() => {
  if (!existing.value) return ''
  if (existing.value.parkingLotName) return existing.value.parkingLotName
  const lot = lots.value.find((row) => String(row.id) === String(existing.value.parkingLotId))
  return lot ? (lot.name || `停车场#${lot.id}`) : ''
})

function detainStatusText(status) {
  const map = { IN_YARD: '未出场', OUT: '已出场', CLEARED: '已清理' }
  return map[status] || status || '-'
}

/** 入库记录的停放信息：场地 / 区域 / 车位。 */
function recordParkText(d) {
  const parts = []
  if (d.parkingLotName) parts.push(d.parkingLotName)
  if (d.parkingAreaName) parts.push(d.parkingAreaName)
  if (d.stallNo) parts.push(`车位 ${d.stallNo}`)
  return parts.length ? parts.join(' · ') : '-'
}

const areaNames = computed(() => areas.value.map((a) => a.name || `区域#${a.id}`))
const areaIndex = computed(() => {
  const idx = areas.value.findIndex((a) => String(a.id) === String(form.parkingAreaId))
  return idx < 0 ? 0 : idx
})
const selectedAreaName = computed(() => {
  const area = areas.value.find((row) => String(row.id) === String(form.parkingAreaId))
  return area ? area.name : ''
})
const detainDeptNames = computed(() => detainDepts.value.map((row) => row.name))
const rescueMethodNames = computed(() => rescueMethods.value.map((row) => row.name))
const detainDeptIndex = computed(() => {
  const idx = detainDeptNames.value.indexOf(form.detainDept)
  return idx < 0 ? 0 : idx
})
const rescueMethodIndex = computed(() => {
  const idx = rescueMethodNames.value.indexOf(form.rescueMethod)
  return idx < 0 ? 0 : idx
})
const primaryLabel = computed(() => {
  if (submitting.value) return '提交中…'
  if (step.value < 3) return '下一步'
  return isEdit.value ? '保存修改' : '确定提交'
})

const isEdit = computed(() => detainId.value != null)

function formatNow() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 19)
}

onLoad(async (q) => {
  if (!requirePageAccess('rescuer')) return
  id.value = q.id
  detainId.value = q.detainId ? Number(q.detainId) : null
  if (isEdit.value) uni.setNavigationBarTitle({ title: '修改入库信息' })
  await Promise.all([loadTask(), loadLots(), loadMe(), loadDicts()])
  if (isEdit.value) {
    await loadEditDetain()
  } else {
    loadEntryNo()
  }
})

/** 编辑模式：把已有入库登记回填到表单。 */
async function loadEditDetain() {
  try {
    const res = await getDetainDetail(detainId.value)
    const d = res.data || null
    if (!d) {
      uni.showToast({ title: '入库记录不存在', icon: 'none' })
      return
    }
    if (d.status !== 'IN_YARD') {
      uni.showToast({ title: '已出场记录不可修改', icon: 'none' })
      uni.navigateBack()
      return
    }
    editRecord.value = d
    entryNo.value = d.entryNo || ''
    form.detainNo = d.detainNo || ''
    form.plateNo = d.plateNo || ''
    form.vehicleType = d.vehicleType || ''
    form.brandModel = d.brandModel || ''
    form.vehicleColor = d.vehicleColor || ''
    form.mileage = d.mileage || ''
    form.importantEquipment = d.importantEquipment || ''
    form.hasKey = d.hasKey || ''
    form.keyNo = d.keyNo || ''
    form.sourceArea = d.sourceArea || ''
    form.detainDept = d.detainDept || ''
    form.rescuerName = d.rescuerName || form.rescuerName
    form.rescueReason = d.rescueReason || form.rescueReason
    form.rescueMethod = d.rescueMethod || ''
    form.rescueTime = d.rescueTime ? formatTime(d.rescueTime) : form.rescueTime
    form.rescueAddress = d.rescueAddress || ''
    form.stallNo = d.stallNo || ''
    form.remark = d.remark || ''
    form.parkingLotId = d.parkingLotId != null ? String(d.parkingLotId) : ''
    await loadAreas(form.parkingLotId)
    form.parkingAreaId = d.parkingAreaId != null ? String(d.parkingAreaId) : ''
    try {
      const mediaRes = await listDetainMedia(detainId.value)
      existingParkPhotos.value = (mediaRes.data || []).filter((m) => m.bizType === 'PARK')
    } catch (_) {
      existingParkPhotos.value = []
    }
  } catch (e) {
    uni.showToast({ title: (e && e.message) || '加载入库记录失败', icon: 'none' })
  }
}

async function loadTask() {
  try {
    const res = await getTask(id.value)
    const data = res.data || {}
    const o = data.order || null
    const allAccidentVehicles = o?.accidentVehicles || []
    const aid = data.assignmentId ?? null
    detains.value = data.detains || []
    hasAccidentVehicles.value = allAccidentVehicles.length > 0
    // 只提供「我认领且未终态」的事故车入库：DONE/SELF_LEFT 的车辆不能再产生第二条在库记录
    accidentVehicles.value = allAccidentVehicles.filter(
      (v) =>
        v.handleAssignmentId != null &&
        v.handleAssignmentId === aid &&
        (v.handleStatus === 'PENDING' || v.handleStatus === 'HANDLING')
    )
    if (accidentVehicles.value.length) {
      applyVehicle(accidentVehicles.value[0])
    } else if (hasAccidentVehicles.value) {
      // 已无可登记车辆时，用已在库记录回填车牌，才能显示「该车辆已入库」而不是空白表单
      const inYard = detains.value.find((d) => d && d.status === 'IN_YARD')
      if (inYard) form.plateNo = inYard.plateNo || ''
    }
    if (o?.accidentAddress && !form.rescueAddress) form.rescueAddress = o.accidentAddress
    await loadDamage()
  } catch (_) {}
}

function applyVehicle(v) {
  if (!v) return
  selectedVehicle.value = v
  form.plateNo = v.plateNo || ''
  if (v.vehicleTypeName) form.vehicleType = v.vehicleTypeName
}

function selectVehicle(v) {
  applyVehicle(v)
  vehiclePickerVisible.value = false
  loadDamage()
}

async function loadDamage() {
  try {
    const res = await listMedia(id.value)
    const all = (res.data || []).filter((m) => m.bizType === 'DAMAGE')
    // 只展示本次入库这辆车的现场照片（含历史上未关联车辆的老照片），
    // 避免多车工单把别人的照片显示成本车照片。
    const avId = currentAccidentVehicleId()
    damagePhotos.value =
      avId != null
        ? all.filter((m) => m.accidentVehicleId === avId || m.accidentVehicleId == null)
        : all.filter((m) => m.accidentVehicleId == null)
  } catch (_) {
    damagePhotos.value = []
  }
}

async function loadMe() {
  try {
    const res = await getMe()
    const data = res.data || {}
    form.rescuerName = data.realName || data.username || ''
  } catch (_) {}
}

async function loadEntryNo() {
  try {
    const res = await getTaskEntryNo(id.value)
    entryNo.value = res.data || ''
  } catch (_) {
    entryNo.value = ''
  }
}

async function loadLots() {
  try {
    const res = await listRescuerParkingLots()
    lots.value = res.data || []
  } catch (_) {
    lots.value = []
    uni.showToast({ title: '停车场列表加载失败', icon: 'none' })
  }
}

async function loadDicts() {
  try {
    const legacyRes = await listLegacyDetainOptions()
    const legacy = legacyRes.data || {}
    detainDepts.value = (legacy.depts || []).map((name) => ({ name }))
    rescueMethods.value = (legacy.methods || []).map((name) => ({ name }))
    typeNames.value = legacy.types || []
    colorNames.value = legacy.colors || []
  } catch (_) {
    detainDepts.value = []
    rescueMethods.value = []
    typeNames.value = []
    colorNames.value = []
  }
}

async function loadAreas(lotId) {
  areas.value = []
  form.parkingAreaId = ''
  if (!lotId) return
  try {
    const res = await listRescuerParkingAreas(lotId)
    areas.value = res.data || []
  } catch (_) {
    areas.value = []
  }
}

function onTypePick(e) {
  form.vehicleType = typeNames.value[Number(e.detail.value)] || ''
}

function onColorPick(e) {
  form.vehicleColor = colorNames.value[Number(e.detail.value)] || ''
}

function onDetainDeptPick(e) {
  const idx = Number(e.detail.value)
  form.detainDept = detainDeptNames.value[idx] || ''
}

function onRescueMethodPick(e) {
  const idx = Number(e.detail.value)
  form.rescueMethod = rescueMethodNames.value[idx] || ''
}

function onLotChange(e) {
  const idx = Number(e.detail.value)
  const lot = lots.value[idx]
  form.parkingLotId = lot ? String(lot.id) : ''
  loadAreas(lot ? lot.id : null)
}

function onAreaChange(e) {
  const idx = Number(e.detail.value)
  const area = areas.value[idx]
  form.parkingAreaId = area ? String(area.id) : ''
}

async function uploadSceneItem(item) {
  if (!item) return
  try {
    await uploadMedia(id.value, item, 'DAMAGE', currentAccidentVehicleId())
    uni.showToast({ title: '上传成功', icon: 'success' })
    await loadDamage()
  } catch (e) {
    uni.showToast({ title: e?.message || '附件上传失败', icon: 'none', duration: 2500 })
  }
}

async function pickScenePhoto() {
  try {
    const items = await choosePhotos({
      count: 1,
      sizeType: ['compressed'],
      sourceType: ['camera', 'album']
    })
    await uploadSceneItem(items?.[0])
  } catch (_) {}
}

async function pickSceneFile() {
  try {
    const items = await chooseFiles({ count: 1 })
    await uploadSceneItem(items?.[0])
  } catch (_) {}
}

/** 入库登记对应的事故车 id；多车工单按当前车牌匹配，匹配不到则不关联。 */
function currentAccidentVehicleId() {
  const plate = String(form.plateNo || '').trim()
  if (!plate) return accidentVehicles.value.length === 1 ? accidentVehicles.value[0].id : null
  const hit = accidentVehicles.value.find((v) => String(v.plateNo || '').trim() === plate)
  if (hit) return hit.id
  return accidentVehicles.value.length === 1 ? accidentVehicles.value[0].id : null
}

async function pickParkPhoto() {
  try {
    const items = await choosePhotos({
      count: 1,
      sizeType: ['compressed'],
      sourceType: ['camera', 'album']
    })
    if (!items?.[0]) return
    parkPhotos.value = [...parkPhotos.value, items[0]]
  } catch (_) {}
}

async function pickParkFile() {
  try {
    const items = await chooseFiles({ count: 1 })
    if (!items?.[0]) return
    parkPhotos.value = [...parkPhotos.value, items[0]]
  } catch (_) {}
}

function previewLocal(list, index) {
  const urls = list.filter((item) => isImageMedia(item.path, item.name)).map((item) => item.path)
  const current = list[index]?.path
  if (!urls.length || !current) return
  uni.previewImage({ urls, current })
}

function previewServer(index) {
  const urls = damagePhotos.value
    .filter((m) => isImageMedia(m.filePath))
    .map((m) => mediaUrl(m.filePath))
  const current = mediaUrl(damagePhotos.value[index]?.filePath)
  if (!urls.length || !current) return
  uni.previewImage({ urls, current })
}

function previewServerList(list, filePath) {
  const urls = list.filter((m) => isImageMedia(m.filePath)).map((m) => mediaUrl(m.filePath))
  if (!urls.length) return
  uni.previewImage({ urls, current: mediaUrl(filePath) })
}

async function fillLocation() {
  try {
    const fix = await getCurrentFix()
    const text = fix.address || `${Number(fix.latitude).toFixed(6)},${Number(fix.longitude).toFixed(6)}`
    form.rescueAddress = form.rescueAddress ? `${form.rescueAddress} ${text}` : text
  } catch (_) {
    uni.showToast({ title: '定位失败', icon: 'none' })
  }
}

function onPrimary() {
  if (submitting.value) return
  if (step.value === 1) {
    if (!String(form.detainNo || '').trim() || !String(form.plateNo || '').trim()) {
      uni.showToast({ title: '请填写扣押编码和车牌', icon: 'none' })
      return
    }
    if (!String(form.vehicleType || '').trim()) {
      uni.showToast({ title: '请选择车辆类型', icon: 'none' })
      return
    }
    const protection = String(form.importantEquipment || '').trim()
    if (protection !== '是' && protection !== '否') {
      uni.showToast({ title: '请选择车辆保护', icon: 'none' })
      return
    }
    const hasKey = String(form.hasKey || '').trim()
    if (hasKey !== 'YES' && hasKey !== 'NO') {
      uni.showToast({ title: '请选择有无钥匙', icon: 'none' })
      return
    }
    step.value = 2
    return
  }
  if (step.value === 2) {
    if (!String(form.detainDept || '').trim()) {
      uni.showToast({ title: '请选择扣押部门', icon: 'none' })
      return
    }
    if (!String(form.rescueMethod || '').trim()) {
      uni.showToast({ title: '请选择施救方式', icon: 'none' })
      return
    }
    if (!String(form.rescueAddress || '').trim()) {
      uni.showToast({ title: '请填写施救地点', icon: 'none' })
      return
    }
    step.value = 3
    return
  }
  onSubmit()
}

function toIso(value) {
  const text = String(value || '').trim()
  if (!text) return null
  return text.replace(' ', 'T')
}

function goBack() {
  uni.navigateBack()
}

async function onSubmit() {
  const plate = String(form.plateNo || '').trim()
  const detainNo = String(form.detainNo || '').trim()
  const lotId = Number(form.parkingLotId)
  if (!detainNo || !plate || !Number.isFinite(lotId) || !lotId) {
    uni.showToast({ title: '请填写扣押编码、车牌并选择停车场', icon: 'none' })
    return
  }
  const missing = missingCheckinField(form)
  if (missing) {
    uni.showToast({ title: missing, icon: 'none' })
    return
  }
  const body = { plateNo: plate, parkingLotId: lotId }
  if (form.parkingAreaId) body.parkingAreaId = Number(form.parkingAreaId)
  const put = (key, val) => {
    const s = String(val || '').trim()
    if (s) body[key] = s
  }
  put('vehicleType', form.vehicleType)
  put('brandModel', form.brandModel)
  put('vehicleColor', form.vehicleColor)
  put('mileage', form.mileage)
  put('importantEquipment', form.importantEquipment)
  put('hasKey', form.hasKey)
  put('keyNo', form.keyNo)
  put('sourceArea', form.sourceArea)
  put('detainDept', form.detainDept)
  put('rescueReason', form.rescueReason)
  put('rescueMethod', form.rescueMethod)
  put('rescueAddress', form.rescueAddress)
  put('stallNo', form.stallNo)
  put('remark', form.remark)
  const iso = toIso(form.rescueTime)
  if (iso) body.rescueTime = iso

  submitting.value = true
  try {
    if (isEdit.value) {
      await updateDetainInfo(detainId.value, body)
      await uploadParkPhotos(detainId.value)
      uni.showToast({ title: '已保存修改', icon: 'success' })
      submitting.value = false
      setTimeout(() => uni.navigateBack(), 500)
      return
    }
    const createBody = { detainNo, ...body }
    if (entryNo.value) createBody.entryNo = entryNo.value
    const res = await detainInTask(id.value, createBody)
    const created = res.data || {}
    if (created.id) await uploadParkPhotos(created.id)
    uni.showToast({ title: `已入库 ${created.detainNo || detainNo}`, icon: 'success' })
    submitting.value = false
    // 刷新工单：刚入库的车会退出可登记列表，能立刻接着登记下一辆
    await loadTask()
    const next = switchableVehicles.value[0]
    if (next) {
      resetFormFor(next)
      uni.showToast({ title: `已入库，请继续登记 ${next.plateNo || '下一辆'}`, icon: 'none', duration: 2500 })
      return
    }
    setTimeout(() => uni.navigateBack(), 600)
  } catch (e) {
    submitting.value = false
    uni.showToast({ title: e?.message || '提交失败', icon: 'none', duration: 2500 })
  }
}

/** 上传本次选择的停放照片；个别失败不阻断主流程，但会提示。 */
async function uploadParkPhotos(detainIdValue) {
  let failed = 0
  for (const item of parkPhotos.value) {
    try {
      await uploadDetainPhoto(detainIdValue, item)
    } catch (_) {
      failed += 1
    }
  }
  if (failed) {
    uni.showToast({ title: `${failed} 张停放照片上传失败，可稍后重试`, icon: 'none', duration: 2500 })
  }
  parkPhotos.value = []
}

function goRecordDetail(d) {
  if (!d || !d.id) return
  uni.navigateTo({ url: `/pages/task/detain-detail?id=${d.id}&orderId=${id.value}` })
}

/** 切到下一辆事故车时清空本次录入内容，保留停车场/区域等通用信息。 */
function resetFormFor(vehicle) {
  selectedVehicle.value = vehicle || null
  form.plateNo = vehicle?.plateNo || ''
  form.vehicleType = vehicle?.vehicleTypeName || ''
  form.detainNo = ''
  form.brandModel = ''
  form.vehicleColor = ''
  form.mileage = ''
  form.importantEquipment = ''
  form.hasKey = ''
  form.keyNo = ''
  form.stallNo = ''
  form.remark = ''
  form.rescueTime = formatNow()
  parkPhotos.value = []
  step.value = 1
  loadEntryNo()
  loadDamage()
}
</script>

<style scoped>
.stepper {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  padding: 12rpx 8rpx 28rpx;
}
.step {
  width: 140rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  color: #999;
}
.step.current,
.step.done {
  color: #2979ff;
}
.dot {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  border: 2rpx solid #ccc;
  text-align: center;
  line-height: 44rpx;
  font-size: 24rpx;
  background: #fff;
  margin-bottom: 8rpx;
}
.step.current .dot,
.step.done .dot {
  border-color: #2979ff;
  background: #2979ff;
  color: #fff;
}
.step-title {
  font-size: 24rpx;
}
.step-sub {
  font-size: 20rpx;
  color: #bbb;
}
.bar {
  flex: 1;
  height: 4rpx;
  background: #ddd;
  margin-top: 24rpx;
}
.bar.on {
  background: #2979ff;
}
.picker-value.placeholder {
  color: #999;
  -webkit-text-fill-color: #999;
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
.plate-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.plate-input {
  flex: 1;
}
.link {
  color: #2979ff;
  font-size: 26rpx;
  flex-shrink: 0;
}
.hint {
  margin-top: 8rpx;
  font-size: 22rpx;
  color: #999;
  line-height: 1.5;
}
.switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 24rpx 0;
  border-bottom: 1px solid #eee;
}
.switch-row:last-child {
  border-bottom: none;
}
.switch-plate {
  font-size: 30rpx;
  font-weight: 600;
}
.switch-sub {
  font-size: 24rpx;
  color: #2979ff;
}
.record-item {
  margin-top: 16rpx;
  padding: 20rpx;
  border-radius: 12rpx;
  background: #f7f9fc;
}
.record-item + .record-item {
  margin-top: 16rpx;
}
.record-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}
.record-plate {
  font-size: 30rpx;
  font-weight: 600;
}
.record-status {
  flex-shrink: 0;
  padding: 2rpx 14rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  color: #1b7f3b;
  background: #e6f5ec;
}
.record-status-muted {
  color: #8a93a5;
  background: #eef1f5;
}
.record-more {
  color: #2979ff;
  font-size: 24rpx;
}
.edit-banner {
  margin-bottom: 20rpx;
  padding: 16rpx 20rpx;
  border-radius: 12rpx;
  background: #eef4ff;
  color: #2979ff;
  font-size: 24rpx;
}
.record-item {
  cursor: pointer;
}
.area {
  min-height: 140rpx;
}
.line {
  margin-top: 12rpx;
  font-size: 26rpx;
  color: #333;
}
.media-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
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
  color: #999;
  font-size: 24rpx;
  border: 1px dashed #ccc;
}
.loc-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.loc-input {
  flex: 1;
}
.plate-kb {
  flex: none;
  color: #2979ff;
  border: 1px solid #2979ff;
  border-radius: 8rpx;
  padding: 12rpx 16rpx;
  font-size: 26rpx;
  background: #fff;
}
.loc-btn {
  color: #2979ff;
  padding: 20rpx 12rpx;
  font-size: 28rpx;
  flex-shrink: 0;
}
.picker-mask {
  position: fixed;
  left: 0; right: 0; top: 0; bottom: 0;
  background: rgba(0,0,0,0.4);
  z-index: 20;
  display: flex;
  align-items: flex-end;
}
.picker-sheet {
  width: 100%;
  background: #fff;
  border-radius: 16rpx 16rpx 0 0;
  padding: 24rpx 32rpx 48rpx;
}
.picker-title { font-size: 30rpx; font-weight: 600; margin-bottom: 16rpx; }
.picker-item {
  padding: 20rpx 0;
  border-bottom: 1px solid #eee;
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}
.picker-sub { color: #999; font-size: 24rpx; }
.picker-cancel { text-align: center; color: #666; padding: 28rpx 0 8rpx; }
</style>
