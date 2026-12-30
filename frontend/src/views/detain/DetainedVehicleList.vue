<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h1>扣留车辆</h1>
        <p class="subtitle">入库、出库、清理与吊牌打印。入库不关联事故工单。</p>
        <p class="counts">未出场 {{ counts.IN_YARD }} · 已出场 {{ counts.OUT }} · 已清理 {{ counts.CLEARED }}</p>
      </div>
      <div class="header-actions">
        <div class="column-picker">
          <button type="button" class="secondary" @click="columnPickerOpen = !columnPickerOpen">列设置</button>
          <div v-if="columnPickerOpen" class="column-panel">
            <label v-for="column in DETAIN_LIST_COLUMNS" :key="column.key" class="column-option">
              <input
                type="checkbox"
                :checked="visibleColumns.includes(column.key)"
                @change="toggleColumn(column.key)"
              />
              {{ column.label }}
            </label>
            <button type="button" class="secondary" @click="resetColumns">恢复默认</button>
          </div>
        </div>
        <button type="button" class="secondary" :disabled="exporting" @click="onExport">
          {{ exporting ? '导出中…' : '导出 Excel' }}
        </button>
        <router-link v-auth="'hangtag:manage'" to="/detained-vehicles/hangtags" class="secondary hangtag-board-link">
          入库吊牌
        </router-link>
        <button v-auth="'detain:add'" type="button" @click="openCreate">入库</button>
      </div>
    </div>

    <div class="panel filters">
      <label>
        车牌
        <input
          v-model.trim="filters.plateNo"
          class="filter-control"
          placeholder="请输入车牌号"
          @keyup.enter="onQuery"
        />
      </label>
      <label>
        扣留编号
        <input
          v-model.trim="filters.detainNo"
          class="filter-control"
          placeholder="请输入扣留编号"
          @keyup.enter="onQuery"
        />
      </label>
      <label>
        状态
        <FilterSelect v-model="filters.status" :options="statusOptions" placeholder="全部状态" />
      </label>
      <label>
        停车场
        <FilterSelect v-model="filters.parkingLotId" :options="parkingLotOptions" placeholder="全部停车场" />
      </label>
      <label>
        扣押部门
        <FilterSelect v-model="filters.detainDept" :options="detainDeptOptions" placeholder="全部部门" />
      </label>
      <label>
        施救人员
        <input
          v-model.trim="filters.rescuerName"
          class="filter-control"
          placeholder="请输入姓名"
          @keyup.enter="onQuery"
        />
      </label>
      <div class="filter-range">
        <span class="filter-range-label">入库时间</span>
        <FilterDateTime v-model="filters.inTimeFrom" placeholder="开始时间" />
        <span class="filter-range-sep">至</span>
        <FilterDateTime v-model="filters.inTimeTo" placeholder="结束时间" />
      </div>
      <div class="filter-range">
        <span class="filter-range-label">出场时间</span>
        <FilterDateTime v-model="filters.outTimeFrom" placeholder="开始时间" />
        <span class="filter-range-sep">至</span>
        <FilterDateTime v-model="filters.outTimeTo" placeholder="结束时间" />
      </div>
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
            <th v-if="showColumn('id')">ID</th>
            <th v-if="showColumn('plateNo')">车牌号码</th>
            <th v-if="showColumn('rescueTime')">施救时间</th>
            <th v-if="showColumn('brandModel')">厂牌型号</th>
            <th v-if="showColumn('entryNo')">入场编号</th>
            <th v-if="showColumn('detainNo')">扣押编码</th>
            <th v-if="showColumn('parkingLotName')">停放场地</th>
            <th v-if="showColumn('yardArea')">停放区域</th>
            <th v-if="showColumn('vehicleType')">车辆类型</th>
            <th v-if="showColumn('vehicleColor')">车辆颜色</th>
            <th v-if="showColumn('mileage')">行驶里程</th>
            <th v-if="showColumn('importantEquipment')">车辆保护</th>
            <th v-if="showColumn('hasKey')">有无钥匙</th>
            <th v-if="showColumn('keyNo')">钥匙编号</th>
            <th v-if="showColumn('detainDept')">扣押部门</th>
            <th v-if="showColumn('rescuerName')">施救人员</th>
            <th v-if="showColumn('rescueReason')">施救原因</th>
            <th v-if="showColumn('rescueMethod')">施救方式</th>
            <th v-if="showColumn('rescueAddress')">施救地点</th>
            <th v-if="showColumn('stallNo')">车位编号</th>
            <th v-if="showColumn('outTime')">出场时间</th>
            <th v-if="showColumn('clearedAt')">清理时间</th>
            <th v-if="showColumn('clerkName')">经办人</th>
            <th v-if="showColumn('status')">状态</th>
            <th class="actions-cell">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in vehicles" :key="row.id">
            <td v-if="showColumn('id')">{{ row.id }}</td>
            <td v-if="showColumn('plateNo')" class="plate-cell">{{ row.plateNo || '—' }}</td>
            <td v-if="showColumn('rescueTime')">{{ formatTime(row.rescueTime) }}</td>
            <td v-if="showColumn('brandModel')">{{ row.brandModel || '—' }}</td>
            <td v-if="showColumn('entryNo')">{{ row.entryNo || '—' }}</td>
            <td v-if="showColumn('detainNo')">{{ row.detainNo || '—' }}</td>
            <td v-if="showColumn('parkingLotName')">{{ row.parkingLotName || '—' }}</td>
            <td v-if="showColumn('yardArea')">{{ yardArea(row) }}</td>
            <td v-if="showColumn('vehicleType')">{{ row.vehicleType || '—' }}</td>
            <td v-if="showColumn('vehicleColor')">{{ row.vehicleColor || '—' }}</td>
            <td v-if="showColumn('mileage')">{{ row.mileage || '—' }}</td>
            <td v-if="showColumn('importantEquipment')">{{ row.importantEquipment || '—' }}</td>
            <td v-if="showColumn('hasKey')">{{ keyLabel(row.hasKey) }}</td>
            <td v-if="showColumn('keyNo')">{{ row.keyNo || '—' }}</td>
            <td v-if="showColumn('detainDept')">{{ row.detainDept || '—' }}</td>
            <td v-if="showColumn('rescuerName')">{{ row.rescuerName || '—' }}</td>
            <td v-if="showColumn('rescueReason')">{{ reasonLabel(row.rescueReason) }}</td>
            <td v-if="showColumn('rescueMethod')">{{ row.rescueMethod || '—' }}</td>
            <td v-if="showColumn('rescueAddress')">{{ row.rescueAddress || '—' }}</td>
            <td v-if="showColumn('stallNo')">{{ row.stallNo || '—' }}</td>
            <td v-if="showColumn('outTime')">{{ formatTime(row.outTime) }}</td>
            <td v-if="showColumn('clearedAt')">{{ formatTime(row.clearedAt) }}</td>
            <td v-if="showColumn('clerkName')">{{ clerkName(row) }}</td>
            <td v-if="showColumn('status')">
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
                v-if="row.status === 'IN_YARD'"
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
            <td :colspan="visibleColumns.length + 1" class="empty-cell">暂无扣留车辆</td>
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

    <div v-if="formVisible" class="modal" @click.self="closeForm">
      <form class="modal-card detain-form" @submit.prevent="onSubmit">
        <h2>{{ editingId ? '编辑扣留车辆' : '入库登记' }}</h2>
        <p class="form-section">车辆信息</p>
        <label>
          <span>扣押编码（强凭编码） <span class="req">*</span></span>
          <input v-model.trim="form.detainNo" :disabled="!!editingId" required placeholder="请填写强制扣押凭证编码" />
        </label>
        <label>
          <span>车牌号码 <span class="req">*</span></span>
          <input v-model.trim="form.plateNo" required placeholder="请填写车牌号码" />
        </label>
        <label>
          <span>车辆类型 <span class="req">*</span></span>
          <select v-model="form.vehicleType" required>
            <option value="">请选择车辆类型</option>
            <option v-for="name in formVehicleTypeOptions" :key="name" :value="name">{{ name }}</option>
          </select>
        </label>
        <label>
          车辆颜色
          <select v-model="form.vehicleColor">
            <option value="">请选择车辆颜色</option>
            <option v-for="name in formVehicleColorOptions" :key="name" :value="name">{{ name }}</option>
          </select>
        </label>
        <label>
          <span>车辆保护 <span class="req">*</span></span>
          <select v-model="form.importantEquipment" required>
            <option value="">请选择车辆保护</option>
            <option value="是">是</option>
            <option value="否">否</option>
            <option
              v-if="form.importantEquipment && form.importantEquipment !== '是' && form.importantEquipment !== '否'"
              :value="form.importantEquipment"
            >{{ form.importantEquipment }}</option>
          </select>
        </label>
        <label>
          <span>有无钥匙 <span class="req">*</span></span>
          <select v-model="form.hasKey" required>
            <option value="">请选择有无钥匙</option>
            <option value="YES">有</option>
            <option value="NO">无</option>
            <option
              v-if="form.hasKey && form.hasKey !== 'YES' && form.hasKey !== 'NO' && form.hasKey !== '有' && form.hasKey !== '无'"
              :value="form.hasKey"
            >{{ form.hasKey }}</option>
          </select>
        </label>
        <label>
          钥匙编号
          <input v-model.trim="form.keyNo" placeholder="钥匙柜格号，可不填" />
        </label>
        <p class="form-section">施救信息</p>
        <label>
          <span>扣押部门 <span class="req">*</span></span>
          <select v-model="form.detainDept" required>
            <option value="">请选择扣押部门</option>
            <option v-for="name in formDetainDeptOptions" :key="name" :value="name">
              {{ name }}
            </option>
          </select>
        </label>
        <label>
          施救人员
          <input v-model.trim="form.rescuerName" :readonly="!editingId" />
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
          <span>施救方式 <span class="req">*</span></span>
          <select v-model="form.rescueMethod" required>
            <option value="">请选择施救方式</option>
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
          <span>施救地点 <span class="req">*</span></span>
          <input v-model.trim="form.rescueAddress" required placeholder="请填写施救地点" />
        </label>
        <div class="media-block">
          <p>现场照片 {{ sceneFiles.length + mediaOfForm('SCENE').length }} 张</p>
          <div class="media-grid">
            <div v-for="m in mediaOfForm('SCENE')" :key="'s' + m.id" class="thumb-wrap">
              <img v-if="isImageMedia(m.filePath)" :src="mediaUrl(m.filePath)" alt="现场照片" />
              <a v-else class="file-link" :href="mediaUrl(m.filePath)" :download="attachmentLabel(m.filePath)" target="_blank" rel="noopener">{{ attachmentLabel(m.filePath) }}</a>
            </div>
            <div v-for="(item, i) in sceneFiles" :key="'sl' + item.url" class="thumb-wrap">
              <img :src="item.url" alt="现场照片" />
              <button type="button" class="thumb-del" @click="removeLocalPhoto('scene', i)">×</button>
            </div>
          </div>
          <label class="upload-line">
            上传现场照片
            <input type="file" accept="image/*" multiple @change="onPickPhotos('scene', $event)" />
          </label>
        </div>
        <p class="form-section">停放信息</p>
        <label>
          <span>停放场地 <span class="req">*</span></span>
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
          <span>停放区域 <span class="req">*</span></span>
          <select v-model="form.parkingAreaId" required>
            <option value="">请选择停放区域</option>
            <option v-for="area in formAreas" :key="area.id" :value="String(area.id)">
              {{ area.name }}{{ area.status === 'DISABLED' ? '（已停用）' : '' }}
            </option>
          </select>
        </label>
        <label>
          车位编号
          <input v-model.trim="form.stallNo" placeholder="请填写车位编号" />
        </label>
        <label>
          原区域
          <input v-model.trim="form.sourceArea" placeholder="如三大队，可不填" />
        </label>
        <label>
          入库时间
          <input v-model="form.inTime" type="datetime-local" step="1" />
        </label>
        <div class="media-block">
          <p>入场照片 {{ parkFiles.length + mediaOfForm('PARK').length }} 张</p>
          <div class="media-grid">
            <div v-for="m in mediaOfForm('PARK')" :key="'p' + m.id" class="thumb-wrap">
              <img v-if="isImageMedia(m.filePath)" :src="mediaUrl(m.filePath)" alt="入场照片" />
              <a v-else class="file-link" :href="mediaUrl(m.filePath)" :download="attachmentLabel(m.filePath)" target="_blank" rel="noopener">{{ attachmentLabel(m.filePath) }}</a>
            </div>
            <div v-for="(item, i) in parkFiles" :key="'pl' + item.url" class="thumb-wrap">
              <img :src="item.url" alt="入场照片" />
              <button type="button" class="thumb-del" @click="removeLocalPhoto('park', i)">×</button>
            </div>
          </div>
          <label class="upload-line">
            上传入场照片
            <input type="file" accept="image/*" multiple @change="onPickPhotos('park', $event)" />
          </label>
        </div>
        <label>
          备注
          <textarea v-model.trim="form.remark" rows="3" placeholder="请输入备注"></textarea>
        </label>
        <p v-if="formError" class="error">{{ formError }}</p>
        <div class="modal-actions">
          <button type="button" class="secondary" @click="closeForm">取消</button>
          <button type="submit" :disabled="saving">{{ saving ? '保存中…' : '保存' }}</button>
        </div>
      </form>
    </div>

    <div v-if="viewRow" class="modal" @click.self="closeView">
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
          <div><dt>车辆保护</dt><dd>{{ viewRow.importantEquipment || '—' }}</dd></div>
          <div><dt>有无钥匙</dt><dd>{{ keyLabel(viewRow.hasKey) }}</dd></div>
          <div><dt>钥匙编号</dt><dd>{{ viewRow.keyNo || '—' }}</dd></div>
          <div><dt>停车场</dt><dd>{{ viewRow.parkingLotName || '—' }}</dd></div>
          <div><dt>停放区域</dt><dd>{{ viewRow.parkingAreaName || '—' }}</dd></div>
          <div><dt>车位</dt><dd>{{ viewRow.stallNo || '—' }}</dd></div>
          <div><dt>原区域</dt><dd>{{ viewRow.sourceArea || '—' }}</dd></div>
          <div><dt>入库时间</dt><dd>{{ formatTime(viewRow.inTime) }}</dd></div>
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
            <template v-for="m in mediaOf('SCENE')" :key="m.id">
              <img
                v-if="isImageMedia(m.filePath)"
                :src="mediaUrl(m.filePath)"
                alt="现场照片"
                @click="previewSrc = mediaUrl(m.filePath)"
              />
              <a v-else class="file-link" :href="mediaUrl(m.filePath)" :download="attachmentLabel(m.filePath)" target="_blank" rel="noopener">{{ attachmentLabel(m.filePath) }}</a>
            </template>
          </div>
          <p>入库照片</p>
          <div class="media-grid">
            <template v-for="m in mediaOf('PARK')" :key="m.id">
              <img
                v-if="isImageMedia(m.filePath)"
                :src="mediaUrl(m.filePath)"
                alt="入库照片"
                @click="previewSrc = mediaUrl(m.filePath)"
              />
              <a v-else class="file-link" :href="mediaUrl(m.filePath)" :download="attachmentLabel(m.filePath)" target="_blank" rel="noopener">{{ attachmentLabel(m.filePath) }}</a>
            </template>
          </div>
          <p>出场照片</p>
          <div class="media-grid">
            <template v-for="m in mediaOf('OUT')" :key="m.id">
              <img
                v-if="isImageMedia(m.filePath)"
                :src="mediaUrl(m.filePath)"
                alt="出场照片"
                @click="previewSrc = mediaUrl(m.filePath)"
              />
              <a v-else class="file-link" :href="mediaUrl(m.filePath)" :download="attachmentLabel(m.filePath)" target="_blank" rel="noopener">{{ attachmentLabel(m.filePath) }}</a>
            </template>
          </div>
          <p>清理照片</p>
          <div class="media-grid">
            <template v-for="m in mediaOf('CLEAR')" :key="m.id">
              <img
                v-if="isImageMedia(m.filePath)"
                :src="mediaUrl(m.filePath)"
                alt="清理照片"
                @click="previewSrc = mediaUrl(m.filePath)"
              />
              <a v-else class="file-link" :href="mediaUrl(m.filePath)" :download="attachmentLabel(m.filePath)" target="_blank" rel="noopener">{{ attachmentLabel(m.filePath) }}</a>
            </template>
          </div>
          <label class="upload-line">
            补传照片
            <select v-model="uploadBizType">
              <option value="SCENE">现场</option>
              <option value="PARK">入库</option>
              <option value="OUT">出场</option>
              <option value="CLEAR">清理</option>
            </select>
            <input type="file" accept="image/*" @change="onUploadPhoto" />
          </label>
        </div>
        <div class="modal-actions">
          <button type="button" class="secondary" @click="closeView">关闭</button>
        </div>
      </div>
    </div>

    <div v-if="previewSrc" class="modal photo-preview" @click.self="previewSrc = ''">
      <img :src="previewSrc" alt="照片预览" />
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
          <span>出场照片 <span class="req">*</span></span>
          <input type="file" accept="image/*" required @change="onOutFile" />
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
        <p>清理「{{ clearRow.plateNo }}」。入库后可直接清理，清理后不可再编辑，也不能再出库。</p>
        <label>
          清理时间
          <input v-model="clearTime" type="datetime-local" required />
        </label>
        <label>
          <span>清理照片 <span class="req">*</span></span>
          <input type="file" accept="image/*" required @change="onClearFile" />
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
  exportDetains,
  allocateEntryNo,
  checkInDetain,
  updateDetain,
  checkOutDetain,
  clearDetain,
  deleteDetain,
  listDetainMedia,
  uploadDetainMedia
} from '../../api/detain'
import { getMeApi } from '../../api/auth'
import { listParkings, listParkingAreas } from '../../api/parking'
import { listLegacyDetainOptions } from '../../api/dict'
import PaginationBar from '../../components/PaginationBar.vue'
import FilterSelect from '../../components/FilterSelect.vue'
import FilterDateTime from '../../components/FilterDateTime.vue'
import { missingCheckinField } from '../../utils/checkinRequired'
import { attachmentLabel, isImageMedia } from '../../utils/mediaKind'
import { useUserStore } from '../../stores/user'
import {
  DETAIN_LIST_COLUMNS,
  readVisibleColumns,
  writeVisibleColumns
} from '../../utils/detainListColumns'

const userStore = useUserStore()
const columnPickerOpen = ref(false)
const visibleColumns = ref(readVisibleColumns(userStore.username))
const vehicles = ref([])
const pagination = reactive({ page: 1, size: 10, total: 0 })
const parkingLots = ref([])
const loading = ref(false)
const exporting = ref(false)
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
const viewRow = ref(null)
const viewMedias = ref([])
const previewSrc = ref('')
const uploadBizType = ref('OUT')
const outRow = ref(null)
const outTime = ref('')
const outFile = ref(null)
const clearFile = ref(null)
const clearRow = ref(null)
const clearTime = ref('')
const acting = ref(false)
const actionError = ref('')

const formAreas = ref([])
const formMedias = ref([])
const sceneFiles = ref([])
const parkFiles = ref([])

const statusLabels = {
  IN_YARD: '未出场',
  OUT: '已出场',
  CLEARED: '已清理'
}

const enabledParkings = computed(() =>
  parkingLots.value.filter((lot) => lot.status === 'ENABLED')
)

const statusOptions = [
  { value: '', label: '全部状态' },
  { value: 'IN_YARD', label: '未出场' },
  { value: 'OUT', label: '已出场' },
  { value: 'CLEARED', label: '已清理' }
]

const parkingLotOptions = computed(() => [
  { value: '', label: '全部停车场' },
  ...parkingLots.value.map((lot) => ({ value: String(lot.id), label: lot.name }))
])

const detainDeptOptions = computed(() => [
  { value: '', label: '全部部门' },
  ...enabledDetainDepts.value.map((item) => ({ value: item.name, label: item.name }))
])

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

function showColumn(key) {
  return visibleColumns.value.includes(key)
}

function persistColumns(keys) {
  visibleColumns.value = writeVisibleColumns(userStore.username, keys)
}

function toggleColumn(key) {
  const current = visibleColumns.value
  if (current.includes(key)) {
    if (current.length === 1) return
    persistColumns(current.filter((item) => item !== key))
    return
  }
  persistColumns([...current, key])
}

function resetColumns() {
  persistColumns(DETAIN_LIST_COLUMNS.map((column) => column.key))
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
  form.rescueTime = nowLocal()
  form.rescueAddress = ''
  form.remark = ''
  formAreas.value = []
  formMedias.value = []
  clearLocalPhotos()
  formError.value = ''
}

function clearLocalPhotos() {
  for (const item of [...sceneFiles.value, ...parkFiles.value]) {
    URL.revokeObjectURL(item.url)
  }
  sceneFiles.value = []
  parkFiles.value = []
}

function closeForm() {
  clearLocalPhotos()
  formVisible.value = false
}

function mediaOfForm(bizType) {
  return formMedias.value.filter((item) => item.bizType === bizType)
}

function onPickPhotos(kind, event) {
  const files = Array.from(event.target.files || [])
  event.target.value = ''
  const target = kind === 'scene' ? sceneFiles : parkFiles
  for (const file of files) {
    target.value.push({ file, url: URL.createObjectURL(file) })
  }
}

function removeLocalPhoto(kind, index) {
  const target = kind === 'scene' ? sceneFiles : parkFiles
  const [removed] = target.value.splice(index, 1)
  if (removed) URL.revokeObjectURL(removed.url)
}

async function uploadPickedPhotos(detainId) {
  for (const item of sceneFiles.value) {
    await uploadDetainMedia(detainId, item.file, 'SCENE')
  }
  for (const item of parkFiles.value) {
    await uploadDetainMedia(detainId, item.file, 'PARK')
  }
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
  } catch {
    enabledDetainDepts.value = []
    enabledRescueMethods.value = []
  }
}

function currentFilterParams() {
  const params = {}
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
  return params
}

async function onExport() {
  error.value = ''
  exporting.value = true
  try {
    const res = await exportDetains(currentFilterParams())
    const blob = res.data
    const header = String(res.headers?.['content-type'] || res.headers?.['Content-Type'] || '')
    const blobType = blob?.type || ''
    if (/json/i.test(header) || /json/i.test(blobType)) {
      try {
        const body = JSON.parse(await blob.text())
        error.value = body.message || '导出失败'
      } catch (_) {
        error.value = '导出失败'
      }
      return
    }
    const stamp = new Date()
    const p = (n) => String(n).padStart(2, '0')
    const filename = `detain_${stamp.getFullYear()}${p(stamp.getMonth() + 1)}${p(stamp.getDate())}_${p(stamp.getHours())}${p(stamp.getMinutes())}${p(stamp.getSeconds())}.xlsx`
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = filename
    document.body.appendChild(a)
    a.click()
    a.remove()
    URL.revokeObjectURL(url)
  } catch (e) {
    error.value = e.response?.data?.message || e.message || '导出失败'
  } finally {
    exporting.value = false
  }
}

async function loadList() {
  loading.value = true
  error.value = ''
  try {
    const params = { page: pagination.page, size: pagination.size, ...currentFilterParams() }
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

async function openCreate() {
  editingId.value = null
  resetForm()
  formVisible.value = true
  try {
    const [me, no] = await Promise.all([getMeApi(), allocateEntryNo()])
    const profile = me.data || {}
    form.rescuerName = profile.realName || profile.username || ''
    form.entryNo = no.data?.entryNo || ''
    if (!form.entryNo) formError.value = '入场编号生成失败'
  } catch (e) {
    formError.value = e.response?.data?.message || e.message || '入场编号生成失败'
  }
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
  form.hasKey = row.hasKey === '有' ? 'YES' : row.hasKey === '无' ? 'NO' : (row.hasKey || '')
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

function missingRequiredField() {
  return missingCheckinField(form)
}

async function onSubmit() {
  formError.value = ''
  const missing = missingRequiredField()
  if (missing) {
    formError.value = missing
    return
  }
  if (!editingId.value && !form.entryNo) {
    formError.value = '入场编号尚未生成'
    return
  }
  saving.value = true
  let createdId = null
  try {
    if (editingId.value) {
      await updateDetain(editingId.value, payload())
      await uploadPickedPhotos(editingId.value)
    } else {
      const res = await checkInDetain({
        ...payload(),
        detainNo: form.detainNo,
        entryNo: form.entryNo
      })
      createdId = res.data?.id || null
      if (createdId) await uploadPickedPhotos(createdId)
    }
    closeForm()
    await loadList()
  } catch (e) {
    const message = e.response?.data?.message || e.message || '保存失败'
    if (createdId) {
      closeForm()
      error.value = `已入库，但照片上传失败：${message}`
      await loadList()
    } else {
      formError.value = message
    }
  } finally {
    saving.value = false
  }
}

function closeView() {
  previewSrc.value = ''
  viewRow.value = null
}

async function openView(row) {
  previewSrc.value = ''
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
  actionError.value = ''
  if (!outFile.value) {
    actionError.value = '请上传出场照片'
    return
  }
  acting.value = true
  try {
    await uploadDetainMedia(outRow.value.id, outFile.value, 'OUT')
    await checkOutDetain(outRow.value.id, { outTime: toApiTime(outTime.value) })
    outRow.value = null
    await loadList()
  } catch (e) {
    actionError.value = e.response?.data?.message || e.message || '出库失败'
  } finally {
    acting.value = false
  }
}

function openClear(row) {
  if (!row || row.status !== 'IN_YARD') {
    error.value = row && row.status === 'OUT' ? '车辆出库后不能清理' : '仅在库车辆可清理'
    return
  }
  clearRow.value = row
  clearTime.value = nowLocal()
  clearFile.value = null
  actionError.value = ''
}

function onClearFile(event) {
  clearFile.value = event.target.files && event.target.files[0]
}

async function submitClear() {
  if (!clearRow.value || acting.value) return
  if (clearRow.value.status !== 'IN_YARD') {
    actionError.value = clearRow.value.status === 'OUT' ? '车辆出库后不能清理' : '仅在库车辆可清理'
    return
  }
  if (!clearFile.value) {
    actionError.value = '请上传清理照片'
    return
  }
  acting.value = true
  actionError.value = ''
  try {
    await uploadDetainMedia(clearRow.value.id, clearFile.value, 'CLEAR')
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
.header-actions {
  display: flex;
  gap: 0.5rem;
  flex-shrink: 0;
  align-items: flex-start;
}

.hangtag-board-link {
  display: inline-flex;
  align-items: center;
  padding: 0.4rem 0.85rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius);
  background: var(--bg-surface);
  color: var(--text);
  font-size: 0.875rem;
  line-height: 1.4;
  text-decoration: none;
}

.hangtag-board-link:hover {
  background: var(--bg-muted);
  color: var(--text);
}

.column-picker {
  position: relative;
}

.column-panel {
  position: absolute;
  right: 0;
  top: calc(100% + 0.4rem);
  z-index: 5;
  width: 220px;
  max-height: 360px;
  overflow: auto;
  padding: 0.7rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius);
  background: #fff;
  box-shadow: 0 10px 28px rgba(15, 23, 42, 0.16);
}

.column-option {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  margin-bottom: 0.35rem;
  font-size: 0.8125rem;
  color: var(--text);
}

.column-panel .secondary {
  width: 100%;
  margin-top: 0.35rem;
}

.filters {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 0.8rem 0.85rem;
  align-items: end;
  padding: 1rem 1.05rem;
  margin-bottom: 1rem;
  overflow: visible;
}

.filters label {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  font-size: 0.8rem;
  color: var(--text-secondary);
  min-width: 0;
}

.filter-control,
.filters input.filter-control {
  width: 100%;
  height: 36px;
  padding: 0 0.7rem;
  border: 1px solid var(--border-strong);
  border-radius: 8px;
  font-family: inherit;
  font-size: 0.875rem;
  color: var(--text);
  background: #fff;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.filter-control:focus,
.filters input.filter-control:focus {
  outline: none;
  border-color: var(--accent);
  box-shadow: 0 0 0 3px rgba(47, 143, 206, 0.15);
}

.filter-control::placeholder {
  color: #94a3b8;
}

.filter-range {
  grid-column: span 3;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto minmax(0, 1fr);
  align-items: center;
  gap: 0.45rem;
}

.filter-range-label {
  color: var(--text-secondary);
  font-size: 0.8rem;
  white-space: nowrap;
}

.filter-range-sep {
  color: var(--text-secondary);
  font-size: 0.8rem;
}

.filter-actions {
  grid-column: 1 / -1;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 0.5rem;
}

.filter-actions button {
  height: 36px;
  padding: 0 0.95rem;
}

@media (max-width: 1180px) {
  .filters {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .filter-range {
    grid-column: span 3;
  }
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

.detain-form {
  width: min(720px, calc(100vw - 2rem));
}

.form-hint,
.form-section,
.media-block p {
  margin: 0;
}

.form-hint {
  color: var(--text-secondary);
  font-size: 0.8rem;
}

.form-section {
  margin-top: 0.35rem;
  font-size: 0.9rem;
  font-weight: 650;
  color: var(--text);
}

.req {
  color: #d14343;
}

.media-block {
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
  font-size: 0.85rem;
  color: var(--text-secondary);
}

.detain-form textarea {
  padding: 0.5rem 0.65rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius);
  font-family: inherit;
  font-size: 0.875rem;
  color: var(--text);
  resize: vertical;
}

.thumb-wrap {
  position: relative;
}

.thumb-del {
  position: absolute;
  top: 4px;
  right: 4px;
  width: 22px;
  height: 22px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.55);
  color: #fff;
  line-height: 22px;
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

.file-link {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 88px;
  height: 88px;
  padding: 6px;
  box-sizing: border-box;
  border-radius: 6px;
  border: 1px solid var(--border-strong);
  color: #1d4ed8;
  font-size: 12px;
  text-align: center;
  word-break: break-all;
  text-decoration: none;
}

.media-readonly .media-grid img {
  cursor: pointer;
}

.photo-preview {
  align-items: center;
  padding: 2rem 1rem;
  z-index: 1100;
}

.photo-preview img {
  max-width: min(920px, 100%);
  max-height: 86vh;
  border-radius: 8px;
  box-shadow: 0 12px 40px rgba(15, 23, 42, 0.28);
}

.table-scroll {
  overflow-x: auto;
}

.yard-table {
  min-width: 100%;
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
