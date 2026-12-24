<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1>扣留车辆</h1>
        <p class="subtitle">入库、出库、清理与吊牌打印。入库不关联事故工单。</p>
        <p class="counts">未出场 {{ counts.IN_YARD }} · 已出场 {{ counts.OUT }} · 已清理 {{ counts.CLEARED }}</p>
      </div>
      <button v-auth="'detain:add'" type="button" @click="openCreate">入库</button>
    </div>

    <div class="panel filters">
      <label>
        车牌
        <input
          v-model.trim="filters.plateNo"
          placeholder="车牌号"
          @keyup.enter="onQuery"
        />
      </label>
      <label>
        扣留编号
        <input
          v-model.trim="filters.detainNo"
          placeholder="DV…"
          @keyup.enter="onQuery"
        />
      </label>
      <label>
        状态
        <select v-model="filters.status">
          <option value="">全部</option>
          <option value="IN_YARD">未出场</option>
          <option value="OUT">已出场</option>
          <option value="CLEARED">已清理</option>
        </select>
      </label>
      <label>
        停车场
        <select v-model="filters.parkingLotId">
          <option value="">全部</option>
          <option v-for="lot in parkingLots" :key="lot.id" :value="String(lot.id)">
            {{ lot.name }}
          </option>
        </select>
      </label>
      <label>
        扣押部门
        <select v-model="filters.detainDept">
          <option value="">全部</option>
          <option v-for="item in enabledDetainDepts" :key="item.name" :value="item.name">
            {{ item.name }}
          </option>
        </select>
      </label>
      <label>
        施救人员
        <input v-model.trim="filters.rescuerName" placeholder="姓名" @keyup.enter="onQuery" />
      </label>
      <label>
        入库从
        <input v-model="filters.inTimeFrom" type="datetime-local" />
      </label>
      <label>
        入库到
        <input v-model="filters.inTimeTo" type="datetime-local" />
      </label>
      <label>
        出场从
        <input v-model="filters.outTimeFrom" type="datetime-local" />
      </label>
      <label>
        出场到
        <input v-model="filters.outTimeTo" type="datetime-local" />
      </label>
      <div class="filter-actions">
        <button type="button" @click="onQuery">查询</button>
        <button type="button" class="secondary" @click="resetFilters">重置</button>
      </div>
    </div>

    <p v-if="error" class="error">{{ error }}</p>
    <p v-if="loading" class="loading-text">加载中…</p>
    <div v-else class="panel table-scroll">
      <table class="data-table yard-table">
        <thead>
          <tr>
            <th>车牌号码</th>
            <th>厂牌型号</th>
            <th>入场编号</th>
            <th>扣押编码</th>
            <th>停放场地</th>
            <th>停放区域</th>
            <th>车辆类型</th>
            <th>车辆颜色</th>
            <th>行驶里程</th>
            <th>重要装备</th>
            <th>有无钥匙</th>
            <th>钥匙编号</th>
            <th>扣押部门</th>
            <th>施救人员</th>
            <th>施救原因</th>
            <th>施救方式</th>
            <th>施救时间</th>
            <th>施救地点</th>
            <th>车位编号</th>
            <th>出场时间</th>
            <th>清理时间</th>
            <th>经办人</th>
            <th>状态</th>
            <th class="actions-cell">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in vehicles" :key="row.id">
            <td class="plate-cell">{{ row.plateNo || '—' }}</td>
            <td>{{ row.brandModel || '—' }}</td>
            <td>{{ row.entryNo || '—' }}</td>
            <td>{{ row.detainNo || '—' }}</td>
            <td>{{ row.parkingLotName || '—' }}</td>
            <td>{{ yardArea(row) }}</td>
            <td>{{ row.vehicleType || '—' }}</td>
            <td>{{ row.vehicleColor || '—' }}</td>
            <td>{{ row.mileage || '—' }}</td>
            <td>{{ row.importantEquipment || '—' }}</td>
            <td>{{ keyLabel(row.hasKey) }}</td>
            <td>{{ row.keyNo || '—' }}</td>
            <td>{{ row.detainDept || '—' }}</td>
            <td>{{ row.rescuerName || '—' }}</td>
            <td>{{ reasonLabel(row.rescueReason) }}</td>
            <td>{{ row.rescueMethod || '—' }}</td>
            <td>{{ formatTime(row.rescueTime) }}</td>
            <td>{{ row.rescueAddress || '—' }}</td>
            <td>{{ row.stallNo || '—' }}</td>
            <td>{{ formatTime(row.outTime) }}</td>
            <td>{{ formatTime(row.clearedAt) }}</td>
            <td>{{ clerkName(row) }}</td>
            <td>
              <span :class="['badge', statusBadgeClass(row.status)]">
                {{ statusLabel(row.status) }}
              </span>
            </td>
            <td class="actions-cell">
              <div class="actions">
              <button type="button" class="secondary" @click="openView(row)">查看</button>
              <button
                v-if="row.status === 'IN_YARD'"
                v-auth="'detain:edit'"
                type="button"
                @click="openEdit(row)"
              >
                编辑
              </button>
              <button
                v-if="row.status === 'IN_YARD'"
                v-auth="'detain:out'"
                type="button"
                class="secondary"
                @click="openOut(row)"
              >
                出库
              </button>
              <button
                v-if="row.status === 'IN_YARD' || row.status === 'OUT'"
                v-auth="'detain:clear'"
                type="button"
                class="secondary"
                @click="openClear(row)"
              >
                清理
              </button>
              <button
                v-if="row.status === 'IN_YARD'"
                v-auth="'detain:delete'"
                type="button"
                class="secondary"
                @click="onDelete(row)"
              >
                删除
              </button>
              <router-link
                v-auth="'detain:print'"
                :to="`/detained-vehicles/${row.id}/hangtag`"
                class="link-btn"
                target="_blank"
              >
                打印吊牌
              </router-link>
              </div>
            </td>
          </tr>
          <tr v-if="!vehicles.length">
            <td colspan="25" class="empty-cell">暂无扣留车辆</td>
          </tr>
        </tbody>
      </table>
    </div>
    <PaginationBar
      v-if="!loading"
      :page="pagination.page"
      :size="pagination.size"
      :total="pagination.total"
      @update:page="onPageChange"
      @update:size="onSizeChange"
    />

    <div v-if="formVisible" class="modal" @click.self="formVisible = false">
      <form class="modal-card" @submit.prevent="onSubmit">
        <h2>{{ editingId ? '编辑扣留车辆' : '入库登记' }}</h2>
        <label>
          扣押编码
          <input v-model.trim="form.detainNo" :disabled="!!editingId" :required="!editingId" placeholder="请填写扣押编码" />
        </label>
        <label v-if="editingId">
          入场编号
          <input :value="form.entryNo" disabled />
        </label>
        <label>
          车牌
          <input v-model.trim="form.plateNo" required />
        </label>
        <label>
          厂牌型号
          <input v-model.trim="form.brandModel" list="vehicle-brands" placeholder="请选择或填写厂牌型号" />
          <datalist id="vehicle-brands">
            <option v-for="item in brandOptions" :key="item.name" :value="item.name" />
          </datalist>
        </label>
        <label>
          车辆类型
          <select v-model="form.vehicleType">
            <option value="">未填</option>
            <option v-for="name in formVehicleTypeOptions" :key="name" :value="name">{{ name }}</option>
          </select>
        </label>
        <label>
          车辆颜色
          <select v-model="form.vehicleColor">
            <option value="">未填</option>
            <option v-for="name in formVehicleColorOptions" :key="name" :value="name">{{ name }}</option>
          </select>
        </label>
        <label>
          行驶里程
          <input v-model.trim="form.mileage" />
        </label>
        <label>
          重要装备
          <input v-model.trim="form.importantEquipment" />
        </label>
        <label>
          有无钥匙
          <select v-model="form.hasKey">
            <option value="">未填</option>
            <option value="YES">有</option>
            <option value="NO">无</option>
            <option v-if="form.hasKey && form.hasKey !== 'YES' && form.hasKey !== 'NO'" :value="form.hasKey">{{ form.hasKey }}</option>
          </select>
        </label>
        <label>
          钥匙编号
          <input v-model.trim="form.keyNo" placeholder="钥匙柜格号，可不填" />
        </label>
        <label>
          停车场
          <select v-model="form.parkingLotId" required @change="onFormLotChange">
            <option value="" disabled>请选择启用停车场</option>
            <option
              v-for="lot in formParkingOptions"
              :key="lot.id"
              :value="String(lot.id)"
            >
              {{ lot.name }}{{ lot.status === 'DISABLED' ? '（已停用）' : '' }}
            </option>
          </select>
        </label>
        <label>
          停放区域
          <select v-model="form.parkingAreaId">
            <option value="">不选</option>
            <option v-for="area in formAreas" :key="area.id" :value="String(area.id)">
              {{ area.name }}{{ area.status === 'DISABLED' ? '（已停用）' : '' }}
            </option>
          </select>
        </label>
        <label>
          车位编号
          <input v-model.trim="form.stallNo" />
        </label>
        <label>
          扣押部门
          <select v-model="form.detainDept">
            <option value="">未填</option>
            <option v-for="name in formDetainDeptOptions" :key="name" :value="name">
              {{ name }}
            </option>
          </select>
        </label>
        <label>
          施救人员
          <input v-model.trim="form.rescuerName" />
        </label>
        <label>
          施救原因
          <select v-model="form.rescueReason">
            <option value="">未填</option>
            <option value="ACCIDENT">事故</option>
            <option value="ILLEGAL">违法</option>
            <option value="RESCUE">救援</option>
            <option
              v-if="form.rescueReason && !['ACCIDENT', 'ILLEGAL', 'RESCUE'].includes(form.rescueReason)"
              :value="form.rescueReason"
            >{{ reasonLabel(form.rescueReason) }}</option>
          </select>
        </label>
        <label>
          施救方式
          <select v-model="form.rescueMethod">
            <option value="">未填</option>
            <option v-for="name in formRescueMethodOptions" :key="name" :value="name">
              {{ name }}
            </option>
          </select>
        </label>
        <label>
          施救时间
          <input v-model="form.rescueTime" type="datetime-local" step="1" />
        </label>
        <label>
          施救地点
          <input v-model.trim="form.rescueAddress" />
        </label>
        <label>
          备注
          <input v-model.trim="form.remark" />
        </label>
        <div v-if="editingId && formMedias.length" class="media-readonly">
          <p>照片（只读）</p>
          <div class="media-grid">
            <img
              v-for="m in formMedias"
              :key="m.id"
              :src="mediaUrl(m.filePath)"
              :alt="m.bizType"
            />
          </div>
        </div>
        <p v-if="formError" class="error">{{ formError }}</p>
        <div class="modal-actions">
          <button type="button" class="secondary" @click="formVisible = false">取消</button>
          <button type="submit" :disabled="saving">{{ saving ? '保存中…' : '保存' }}</button>
        </div>
      </form>
    </div>

    <div v-if="viewRow" class="modal" @click.self="viewRow = null">
      <div class="modal-card">
        <h2>车辆详情</h2>
        <dl class="detail-grid">
          <div><dt>扣押编号</dt><dd>{{ viewRow.detainNo || '—' }}</dd></div>
          <div><dt>入场编号</dt><dd>{{ viewRow.entryNo || '—' }}</dd></div>
          <div><dt>车牌</dt><dd>{{ viewRow.plateNo || '—' }}</dd></div>
          <div><dt>厂牌型号</dt><dd>{{ viewRow.brandModel || '—' }}</dd></div>
          <div><dt>车辆类型</dt><dd>{{ viewRow.vehicleType || '—' }}</dd></div>
          <div><dt>颜色</dt><dd>{{ viewRow.vehicleColor || '—' }}</dd></div>
          <div><dt>行驶里程</dt><dd>{{ viewRow.mileage || '—' }}</dd></div>
          <div><dt>重要装备</dt><dd>{{ viewRow.importantEquipment || '—' }}</dd></div>
          <div><dt>有无钥匙</dt><dd>{{ keyLabel(viewRow.hasKey) }}</dd></div>
          <div><dt>钥匙编号</dt><dd>{{ viewRow.keyNo || '—' }}</dd></div>
          <div><dt>停车场</dt><dd>{{ viewRow.parkingLotName || '—' }}</dd></div>
          <div><dt>停放区域</dt><dd>{{ viewRow.parkingAreaName || '—' }}</dd></div>
          <div><dt>车位</dt><dd>{{ viewRow.stallNo || '—' }}</dd></div>
          <div><dt>扣押部门</dt><dd>{{ viewRow.detainDept || '—' }}</dd></div>
          <div><dt>施救人员</dt><dd>{{ viewRow.rescuerName || '—' }}</dd></div>
          <div><dt>施救原因</dt><dd>{{ reasonLabel(viewRow.rescueReason) }}</dd></div>
          <div><dt>施救方式</dt><dd>{{ viewRow.rescueMethod || '—' }}</dd></div>
          <div><dt>施救时间</dt><dd>{{ formatTime(viewRow.rescueTime) }}</dd></div>
          <div><dt>施救地点</dt><dd>{{ viewRow.rescueAddress || '—' }}</dd></div>
          <div><dt>状态</dt><dd>{{ statusLabel(viewRow.status) }}</dd></div>
          <div><dt>出场时间</dt><dd>{{ formatTime(viewRow.outTime) }}</dd></div>
          <div><dt>清理时间</dt><dd>{{ formatTime(viewRow.clearedAt) }}</dd></div>
          <div><dt>入库经办人</dt><dd>{{ viewRow.operatorInName || '—' }}</dd></div>
          <div><dt>出库经办人</dt><dd>{{ viewRow.operatorOutName || '—' }}</dd></div>
          <div><dt>备注</dt><dd>{{ viewRow.remark || '—' }}</dd></div>
          <div><dt>关联工单</dt><dd>{{ viewRow.orderNo || '未关联' }}</dd></div>
        </dl>
        <div class="media-readonly">
          <p>现场照片</p>
          <div class="media-grid">
            <img v-for="m in mediaOf('SCENE')" :key="m.id" :src="mediaUrl(m.filePath)" alt="现场照片" />
          </div>
          <p>入库照片</p>
          <div class="media-grid">
            <img v-for="m in mediaOf('PARK')" :key="m.id" :src="mediaUrl(m.filePath)" alt="入库照片" />
          </div>
          <p>出场照片</p>
          <div class="media-grid">
            <img v-for="m in mediaOf('OUT')" :key="m.id" :src="mediaUrl(m.filePath)" alt="出场照片" />
          </div>
          <label class="upload-line">
            补传照片
            <select v-model="uploadBizType">
              <option value="SCENE">现场</option>
              <option value="PARK">入库</option>
              <option value="OUT">出场</option>
            </select>
            <input type="file" accept="image/*" @change="onUploadPhoto" />
          </label>
        </div>
        <div class="modal-actions">
          <button type="button" class="secondary" @click="viewRow = null">关闭</button>
        </div>
      </div>
    </div>

    <div v-if="outRow" class="modal" @click.self="outRow = null">
      <form class="modal-card" @submit.prevent="submitOut">
        <h2>出库</h2>
        <p>将「{{ outRow.plateNo }}」出库。出场时间默认现在，可以改。</p>
        <label>
          出场时间
          <input v-model="outTime" type="datetime-local" required />
        </label>
        <label>
          出场照片
          <input type="file" accept="image/*" @change="onOutFile" />
        </label>
        <p v-if="actionError" class="error">{{ actionError }}</p>
        <div class="modal-actions">
          <button type="button" class="secondary" @click="outRow = null">取消</button>
          <button type="submit" :disabled="acting">{{ acting ? '提交中…' : '确认出库' }}</button>
        </div>
      </form>
    </div>

    <div v-if="clearRow" class="modal" @click.self="clearRow = null">
      <form class="modal-card" @submit.prevent="submitClear">
        <h2>清理</h2>
        <p>清理「{{ clearRow.plateNo }}」。未出场车辆也可以直接清理，清理后不可再编辑。</p>
        <label>
          清理时间
          <input v-model="clearTime" type="datetime-local" required />
        </label>
        <p v-if="actionError" class="error">{{ actionError }}</p>
        <div class="modal-actions">
          <button type="button" class="secondary" @click="clearRow = null">取消</button>
          <button type="submit" :disabled="acting">{{ acting ? '提交中…' : '确认清理' }}</button>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  listDetains,
  checkInDetain,
  updateDetain,
  checkOutDetain,
  clearDetain,
  deleteDetain,
  listDetainMedia,
  uploadDetainMedia
} from '../../api/detain'
import { listParkings, listParkingAreas } from '../../api/parking'
import { listLegacyDetainOptions } from '../../api/dict'
import PaginationBar from '../../components/PaginationBar.vue'

const vehicles = ref([])
const pagination = reactive({ page: 1, size: 10, total: 0 })
const parkingLots = ref([])
const loading = ref(false)
const error = ref('')
const formVisible = ref(false)
const formError = ref('')
const saving = ref(false)
const editingId = ref(null)

const filters = reactive({
  plateNo: '',
  detainNo: '',
  status: '',
  parkingLotId: '',
  detainDept: '',
  rescuerName: '',
  inTimeFrom: '',
  inTimeTo: '',
  outTimeFrom: '',
  outTimeTo: ''
})
const counts = reactive({ IN_YARD: 0, OUT: 0, CLEARED: 0 })

const form = reactive({
  detainNo: '',
  entryNo: '',
  plateNo: '',
  brandModel: '',
  vehicleType: '',
  vehicleColor: '',
  mileage: '',
  importantEquipment: '',
  hasKey: '',
  keyNo: '',
  parkingLotId: '',
  parkingAreaId: '',
  stallNo: '',
  sourceArea: '',
  inTime: '',
  dispatchOrderId: '',
  detainDept: '',
  rescuerName: '',
  rescueReason: '',
  rescueMethod: '',
  rescueTime: '',
  rescueAddress: '',
  remark: ''
})
const enabledDetainDepts = ref([])
const enabledRescueMethods = ref([])
const enabledVehicleTypes = ref([])
const enabledVehicleColors = ref([])
const brandOptions = ref([])
const viewRow = ref(null)
const viewMedias = ref([])
const uploadBizType = ref('OUT')
const outRow = ref(null)
const outTime = ref('')
const outFile = ref(null)
const clearRow = ref(null)
const clearTime = ref('')
const acting = ref(false)
const actionError = ref('')

const formAreas = ref([])
const formMedias = ref([])

const statusLabels = {
  IN_YARD: '未出场',
  OUT: '已出场',
  CLEARED: '已清理'
}

const enabledParkings = computed(() =>
  parkingLots.value.filter((lot) => lot.status === 'ENABLED')
)

/** Edit: include current lot even if DISABLED; reject other disabled lots. */
const formParkingOptions = computed(() => {
  const enabled = enabledParkings.value
  if (!form.parkingLotId) {
    return enabled
  }
  const currentId = String(form.parkingLotId)
  if (enabled.some((lot) => String(lot.id) === currentId)) {
    return enabled
  }
  const current = parkingLots.value.find((lot) => String(lot.id) === currentId)
  return current ? [current, ...enabled] : enabled
})

/** Edit: include the record's current text even if it is not in the dictionary. */
const formDetainDeptOptions = computed(() => {
  const names = enabledDetainDepts.value.map((row) => row.name)
  if (form.detainDept && !names.includes(form.detainDept)) {
    return [form.detainDept, ...names]
  }
  return names
})

const formRescueMethodOptions = computed(() => withCurrent(enabledRescueMethods.value, form.rescueMethod))
const formVehicleTypeOptions = computed(() => withCurrent(enabledVehicleTypes.value, form.vehicleType))
const formVehicleColorOptions = computed(() => withCurrent(enabledVehicleColors.value, form.vehicleColor))

function asDictRows(names) {
  return (names || []).filter(Boolean).map((name) => ({ name }))
}

function withCurrent(rows, current) {
  const names = rows.map((row) => row.name)
  if (current && !names.includes(current)) {
    return [current, ...names]
  }
  return names
}

function statusLabel(status) {
  return statusLabels[status] || status || '—'
}

function statusBadgeClass(status) {
  if (status === 'IN_YARD') return 'badge-success'
  if (status === 'OUT') return 'badge-info'
  return 'badge-muted'
}

function formatTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 19)
}

function mediaUrl(filePath) {
  if (!filePath) return ''
  if (/^https?:\/\//i.test(filePath)) return filePath
  const path = String(filePath).replace(/^\/+/, '')
  return `/uploads/${path}`
}

function nowLocal() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`
}

function toApiTime(value) {
  if (!value) return null
  return value.length === 16 ? `${value}:00` : value
}

function keyLabel(value) {
  if (value === 'YES') return '有'
  if (value === 'NO') return '无'
  return value || '—'
}

function yardArea(row) {
  return row.parkingAreaName || row.sourceArea || '—'
}

function clerkName(row) {
  return row.operatorOutName || row.operatorInName || '—'
}

function reasonLabel(value) {
  return { ACCIDENT: '事故', ILLEGAL: '违法', RESCUE: '救援' }[value] || value || '—'
}

function mediaOf(type) {
  return viewMedias.value.filter((m) => m.bizType === type)
}

function toDatetimeLocal(value) {
  if (!value) return ''
  const text = String(value).replace(' ', 'T')
  return text.length >= 19 ? text.slice(0, 19) : text.slice(0, 16)
}

async function loadFormAreas(lotId, keepAreaId) {
  formAreas.value = []
  if (!lotId) {
    form.parkingAreaId = ''
    return
  }
  try {
    const res = await listParkingAreas(lotId)
    const keep = keepAreaId != null ? String(keepAreaId) : ''
    formAreas.value = (res.data || []).filter(
      (area) => area.status !== 'DISABLED' || String(area.id) === keep
    )
    if (keep && formAreas.value.some((a) => String(a.id) === keep)) {
      form.parkingAreaId = keep
    } else if (!keep) {
      form.parkingAreaId = ''
    }
  } catch {
    formAreas.value = []
  }
}

function onFormLotChange() {
  loadFormAreas(form.parkingLotId, '')
}

function resetForm() {
  form.detainNo = ''
  form.entryNo = ''
  form.plateNo = ''
  form.brandModel = ''
  form.vehicleType = ''
  form.vehicleColor = ''
  form.mileage = ''
  form.importantEquipment = ''
  form.hasKey = ''
  form.keyNo = ''
  form.parkingLotId = ''
  form.parkingAreaId = ''
  form.stallNo = ''
  form.sourceArea = ''
  form.inTime = nowLocal()
  form.dispatchOrderId = ''
  form.detainDept = ''
  form.rescuerName = ''
  form.rescueReason = ''
  form.rescueMethod = ''
  form.rescueTime = ''
  form.rescueAddress = ''
  form.remark = ''
  formAreas.value = []
  formMedias.value = []
  formError.value = ''
}

function resetFilters() {
  filters.plateNo = ''
  filters.detainNo = ''
  filters.status = ''
  filters.parkingLotId = ''
  filters.detainDept = ''
  filters.rescuerName = ''
  filters.inTimeFrom = ''
  filters.inTimeTo = ''
  filters.outTimeFrom = ''
  filters.outTimeTo = ''
  pagination.page = 1
  loadList()
}

function onQuery() {
  pagination.page = 1
  loadList()
}

function onPageChange(p) {
  pagination.page = p
  loadList()
}

function onSizeChange(s) {
  pagination.size = s
  pagination.page = 1
  loadList()
}

async function loadParkings() {
  try {
    const res = await listParkings({ page: 1, size: 100 })
    parkingLots.value = res.data?.list || []
  } catch {
    parkingLots.value = []
  }
}

async function loadDictOptions() {
  try {
    const legacyRes = await listLegacyDetainOptions()
    const legacy = legacyRes.data || {}
    enabledDetainDepts.value = asDictRows(legacy.depts)
    enabledRescueMethods.value = asDictRows(legacy.methods)
    enabledVehicleTypes.value = asDictRows(legacy.types)
    enabledVehicleColors.value = asDictRows(legacy.colors)
    brandOptions.value = legacy.brands || []
  } catch {
    enabledDetainDepts.value = []
    enabledRescueMethods.value = []
  }
}

async function loadList() {
  loading.value = true
  error.value = ''
  try {
    const params = { page: pagination.page, size: pagination.size }
    if (filters.plateNo) params.plateNo = filters.plateNo
    if (filters.detainNo) params.detainNo = filters.detainNo
    if (filters.status) params.status = filters.status
    if (filters.parkingLotId) params.parkingLotId = Number(filters.parkingLotId)
    if (filters.detainDept) params.detainDept = filters.detainDept
    if (filters.rescuerName) params.rescuerName = filters.rescuerName
    if (filters.inTimeFrom) params.inTimeFrom = toApiTime(filters.inTimeFrom)
    if (filters.inTimeTo) params.inTimeTo = toApiTime(filters.inTimeTo)
    if (filters.outTimeFrom) params.outTimeFrom = toApiTime(filters.outTimeFrom)
    if (filters.outTimeTo) params.outTimeTo = toApiTime(filters.outTimeTo)
    const res = await listDetains(params)
    vehicles.value = res.data?.list || []
    pagination.total = res.data?.total ?? 0
    const nextCounts = res.data?.counts || {}
    counts.IN_YARD = nextCounts.IN_YARD || 0
    counts.OUT = nextCounts.OUT || 0
    counts.CLEARED = nextCounts.CLEARED || 0
    if (res.data?.page) pagination.page = res.data.page
    if (res.data?.size) pagination.size = res.data.size
  } catch (e) {
    error.value = e.response?.data?.message || e.message || '加载扣留车辆失败'
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  resetForm()
  formVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  resetForm()
  form.detainNo = row.detainNo || ''
  form.entryNo = row.entryNo || ''
  form.plateNo = row.plateNo || ''
  form.brandModel = row.brandModel || ''
  form.vehicleType = row.vehicleType || ''
  form.vehicleColor = row.vehicleColor || ''
  form.mileage = row.mileage || ''
  form.importantEquipment = row.importantEquipment || ''
  form.hasKey = row.hasKey || ''
  form.keyNo = row.keyNo || ''
  form.parkingLotId = row.parkingLotId != null ? String(row.parkingLotId) : ''
  form.stallNo = row.stallNo || ''
  form.sourceArea = row.sourceArea || ''
  form.inTime = toDatetimeLocal(row.inTime)
  form.dispatchOrderId = row.dispatchOrderId != null ? String(row.dispatchOrderId) : ''
  form.detainDept = row.detainDept || ''
  form.rescuerName = row.rescuerName || ''
  form.rescueReason = { 事故: 'ACCIDENT', 违法: 'ILLEGAL', 救援: 'RESCUE' }[row.rescueReason] || row.rescueReason || ''
  form.rescueMethod = row.rescueMethod || ''
  form.rescueTime = toDatetimeLocal(row.rescueTime)
  form.rescueAddress = row.rescueAddress || ''
  form.remark = row.remark || ''
  formVisible.value = true
  loadFormAreas(form.parkingLotId, row.parkingAreaId)
  listDetainMedia(row.id)
    .then((res) => { formMedias.value = res.data || [] })
    .catch(() => { formMedias.value = [] })
}

function payload() {
  const data = {
    plateNo: form.plateNo,
    vehicleType: form.vehicleType || null,
    brandModel: form.brandModel || null,
    vehicleColor: form.vehicleColor || null,
    mileage: form.mileage || null,
    importantEquipment: form.importantEquipment || null,
    hasKey: form.hasKey || null,
    keyNo: form.keyNo || null,
    parkingLotId: Number(form.parkingLotId),
    parkingAreaId: form.parkingAreaId ? Number(form.parkingAreaId) : null,
    stallNo: form.stallNo || null,
    sourceArea: form.sourceArea || null,
    inTime: toApiTime(form.inTime),
    detainDept: form.detainDept || null,
    rescuerName: form.rescuerName || null,
    rescueReason: form.rescueReason || null,
    rescueMethod: form.rescueMethod || null,
    rescueTime: form.rescueTime
      ? (form.rescueTime.length === 16 ? `${form.rescueTime}:00` : form.rescueTime)
      : null,
    rescueAddress: form.rescueAddress || null,
    remark: form.remark || null
  }
  if (form.dispatchOrderId) {
    data.dispatchOrderId = Number(form.dispatchOrderId)
  } else {
    data.dispatchOrderId = null
  }
  return data
}

async function onSubmit() {
  formError.value = ''
  saving.value = true
  try {
    if (editingId.value) {
      await updateDetain(editingId.value, payload())
    } else {
      await checkInDetain({ ...payload(), detainNo: form.detainNo })
    }
    formVisible.value = false
    await loadList()
  } catch (e) {
    formError.value = e.response?.data?.message || e.message || '保存失败'
  } finally {
    saving.value = false
  }
}

async function openView(row) {
  viewRow.value = row
  uploadBizType.value = 'OUT'
  viewMedias.value = []
  try {
    const res = await listDetainMedia(row.id)
    viewMedias.value = res.data || []
  } catch {
    viewMedias.value = []
  }
}

async function onUploadPhoto(event) {
  const file = event.target.files && event.target.files[0]
  event.target.value = ''
  if (!file || !viewRow.value) return
  try {
    await uploadDetainMedia(viewRow.value.id, file, uploadBizType.value)
    const res = await listDetainMedia(viewRow.value.id)
    viewMedias.value = res.data || []
  } catch (e) {
    error.value = e.response?.data?.message || e.message || '上传失败'
  }
}

function openOut(row) {
  outRow.value = row
  outTime.value = nowLocal()
  outFile.value = null
  actionError.value = ''
}

function onOutFile(event) {
  outFile.value = event.target.files && event.target.files[0]
}

async function submitOut() {
  if (!outRow.value || acting.value) return
  acting.value = true
  actionError.value = ''
  try {
    await checkOutDetain(outRow.value.id, { outTime: toApiTime(outTime.value) })
    if (outFile.value) {
      await uploadDetainMedia(outRow.value.id, outFile.value, 'OUT')
    }
    outRow.value = null
    await loadList()
  } catch (e) {
    actionError.value = e.response?.data?.message || e.message || '出库失败'
  } finally {
    acting.value = false
  }
}

function openClear(row) {
  clearRow.value = row
  clearTime.value = nowLocal()
  actionError.value = ''
}

async function submitClear() {
  if (!clearRow.value || acting.value) return
  acting.value = true
  actionError.value = ''
  try {
    await clearDetain(clearRow.value.id, { clearedAt: toApiTime(clearTime.value) })
    clearRow.value = null
    await loadList()
  } catch (e) {
    actionError.value = e.response?.data?.message || e.message || '清理失败'
  } finally {
    acting.value = false
  }
}

async function onDelete(row) {
  if (!confirm(`删除未出场记录「${row.plateNo}」？只用于录错，删除后不可恢复。`)) return
  error.value = ''
  try {
    await deleteDetain(row.id)
    await loadList()
  } catch (e) {
    error.value = e.response?.data?.message || e.message || '删除失败'
  }
}

onMounted(async () => {
  await loadParkings()
  await loadDictOptions()
  await loadList()
})
</script>

<style scoped>
.filters {
  display: flex;
  flex-wrap: wrap;
  gap: 0.85rem 1rem;
  align-items: flex-end;
  padding: 0.9rem 1rem;
  margin-bottom: 1rem;
}

.filters label {
  display: flex;
  flex-direction: column;
  gap: 0.3rem;
  font-size: 0.8rem;
  color: var(--text-secondary);
  min-width: 140px;
}

.filters input,
.filters select {
  padding: 0.45rem 0.6rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius);
  font-size: 0.875rem;
  color: var(--text);
  background: #fff;
}

.filter-actions {
  display: flex;
  gap: 0.5rem;
  padding-bottom: 0.05rem;
}

.empty-cell {
  text-align: center;
  color: var(--text-secondary);
  padding: 1.25rem 0.75rem;
}

.link-btn {
  display: inline-block;
  padding: 0.28rem 0.55rem;
  font-size: 0.8rem;
  color: var(--accent-hover);
  border: 1px solid var(--border-strong);
  border-radius: var(--radius);
  background: #fff;
  text-decoration: none;
}

.link-btn:hover {
  border-color: #9cc7e6;
  color: var(--accent-hover);
}

.modal-card {
  max-height: 88vh;
  overflow: auto;
}

.media-readonly {
  margin: 0.5rem 0 0.75rem;
  font-size: 0.85rem;
  color: var(--text-secondary);
}

.media-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  margin-top: 0.4rem;
}

.media-grid img {
  width: 88px;
  height: 88px;
  object-fit: cover;
  border-radius: 6px;
  border: 1px solid var(--border-strong);
}

.table-scroll {
  overflow-x: auto;
}

.yard-table {
  min-width: 2400px;
}

.yard-table th,
.yard-table td {
  padding: 0.45rem 0.6rem;
  border-right: 1px solid var(--border);
  white-space: nowrap;
  font-size: 0.8125rem;
}

.yard-table th {
  background: #f3f6f9;
  color: #4b5563;
  font-size: 0.75rem;
}

.plate-cell {
  font-weight: 650;
  color: #1d4f91;
}

.yard-table .actions {
  flex-wrap: nowrap;
}

.counts {
  margin: 0.35rem 0 0;
  color: var(--text-secondary);
  font-size: 0.85rem;
}

.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0.55rem 1rem;
  margin: 0.5rem 0 1rem;
}

.detail-grid dt {
  color: var(--text-secondary);
  font-size: 0.75rem;
}

.detail-grid dd {
  margin: 0.1rem 0 0;
}

.upload-line {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  align-items: center;
  margin-top: 0.75rem;
}
</style>
