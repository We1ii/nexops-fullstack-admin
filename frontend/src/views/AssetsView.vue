<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-radio-group v-model="query.scope" @change="loadList">
            <el-radio-button value="">全部资产</el-radio-button>
            <el-radio-button value="mine">我名下的</el-radio-button>
          </el-radio-group>
          <el-input v-model="query.keyword" placeholder="搜索编号 / 名称 / 型号 / 负责人" clearable style="width: 220px" @keyup.enter="loadList" />
          <el-select v-model="query.category" placeholder="资产分类" clearable style="width: 130px" @change="loadList">
            <el-option label="服务器" value="SERVER" />
            <el-option label="笔记本" value="LAPTOP" />
            <el-option label="网络设备" value="NETWORK" />
            <el-option label="显示器" value="MONITOR" />
            <el-option label="软件许可" value="LICENSE" />
          </el-select>
          <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px" @change="loadList">
            <el-option label="闲置" value="IDLE" />
            <el-option label="使用中" value="IN_USE" />
            <el-option label="维修中" value="MAINTENANCE" />
            <el-option label="已报废" value="SCRAPPED" />
          </el-select>
          <el-button type="primary" plain @click="loadList">查询</el-button>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'asset:edit'" icon="Upload" @click="openImport">Excel 批量导入</el-button>
          <el-button icon="Download" @click="exportCsv">导出 CSV</el-button>
          <el-button v-perm="'asset:edit'" type="primary" icon="Plus" @click="openForm()">新增资产</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" stripe>
        <el-table-column prop="assetCode" label="资产编号" width="145" />
        <el-table-column prop="assetName" label="资产名称" min-width="170" show-overflow-tooltip />
        <el-table-column prop="category" label="分类" width="95">
          <template #default="{ row }">{{ categoryMap[row.category] || row.category }}</template>
        </el-table-column>
        <el-table-column prop="brandModel" label="品牌型号" min-width="150" show-overflow-tooltip />
        <el-table-column prop="location" label="位置" width="140" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="95">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ statusMap[row.status] || row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="ownerName" label="负责人" width="90">
          <template #default="{ row }">{{ row.ownerName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="purchasePrice" label="采购价(¥)" width="110" />
        <el-table-column label="操作" width="185" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openLifecycle(row)">流转/履历</el-button>
            <el-button v-perm="'asset:edit'" link type="primary" @click="openForm(row)">编辑</el-button>
            <el-popconfirm title="确认删除该资产记录？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button v-perm="'asset:delete'" link type="danger">删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-bar">
        <el-pagination
          v-model:current-page="query.current"
          v-model:page-size="query.size"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="loadList"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="editId ? '编辑资产' : '新增资产'" width="600px">
      <el-form :model="form" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="资产编号" required>
              <el-input v-model="form.assetCode" :disabled="!!editId" placeholder="如 SRV-2026-010" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="资产名称" required>
              <el-input v-model="form.assetName" placeholder="如 应用服务器节点" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="分类" required>
              <el-select v-model="form.category" style="width: 100%">
                <el-option label="服务器" value="SERVER" />
                <el-option label="笔记本" value="LAPTOP" />
                <el-option label="网络设备" value="NETWORK" />
                <el-option label="显示器" value="MONITOR" />
                <el-option label="软件许可" value="LICENSE" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option label="闲置" value="IDLE" />
                <el-option label="使用中" value="IN_USE" />
                <el-option label="维修中" value="MAINTENANCE" />
                <el-option label="已报废" value="SCRAPPED" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="品牌型号">
              <el-input v-model="form.brandModel" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="序列号">
              <el-input v-model="form.serialNumber" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="存放位置">
              <el-input v-model="form.location" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="负责人">
              <el-select v-model="form.ownerId" clearable style="width: 100%">
                <el-option v-for="u in userOptions" :key="u.id" :label="u.nickname" :value="u.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属部门">
              <el-input v-model="form.department" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="采购价格">
              <el-input-number v-model="form.purchasePrice" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="采购日期">
              <el-date-picker v-model="form.purchaseDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- Asset Lifecycle & History Drawer -->
    <el-drawer v-model="lifecycleVisible" title="资产全生命周期流转与履历" size="540px">
      <template v-if="activeAsset">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="资产编号">{{ activeAsset.assetCode }}</el-descriptions-item>
          <el-descriptions-item label="当前状态">
            <el-tag :type="statusTag(activeAsset.status)" size="small">{{ statusMap[activeAsset.status] || activeAsset.status }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="资产名称" :span="2">{{ activeAsset.assetName }}</el-descriptions-item>
          <el-descriptions-item label="当前领用人">{{ activeAsset.ownerName || '未领用' }}</el-descriptions-item>
          <el-descriptions-item label="存放位置">{{ activeAsset.location || '-' }}</el-descriptions-item>
        </el-descriptions>

        <div v-if="authStore.hasPerm('asset:edit') && activeAsset.status !== 'SCRAPPED'" class="lifecycle-box">
          <div class="section-title">资产流转操作（含乐观锁防并发）</div>
          <el-form :model="actionForm" label-width="76px" size="small">
            <el-form-item v-if="activeAsset.status === 'IDLE'" label="领用人">
              <el-select v-model="actionForm.targetOwnerId" placeholder="选择领用员工" style="width: 100%">
                <el-option v-for="u in userOptions" :key="u.id" :label="`${u.nickname} (${u.department || ''})`" :value="u.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="新位置">
              <el-input v-model="actionForm.targetLocation" placeholder="可选更新存放位置" />
            </el-form-item>
            <el-form-item label="流转备注">
              <el-input v-model="actionForm.remark" placeholder="填写领用/归还/维修原因" />
            </el-form-item>
          </el-form>
          <div class="action-btns">
            <el-button v-if="activeAsset.status === 'IDLE'" type="primary" size="small" @click="doAssetAction('ASSIGN')">领用出库</el-button>
            <el-button v-if="activeAsset.status === 'IN_USE'" type="success" size="small" @click="doAssetAction('RETURN')">归还入库</el-button>
            <el-button v-if="activeAsset.status !== 'MAINTENANCE'" type="warning" size="small" @click="doAssetAction('REPAIR')">登记送修</el-button>
            <el-button v-if="activeAsset.status === 'MAINTENANCE'" type="success" size="small" @click="doAssetAction('FINISH_REPAIR')">维修完成</el-button>
            <el-popconfirm title="报废后资产不可再流转，确认？" @confirm="doAssetAction('SCRAP')">
              <template #reference>
                <el-button type="danger" size="small" plain>报废处置</el-button>
              </template>
            </el-popconfirm>
          </div>
        </div>

        <div class="lifecycle-box">
          <div class="section-title">流转履历时间线</div>
          <el-timeline>
            <el-timeline-item v-for="log in assetLogs" :key="log.id" :timestamp="log.createTime" type="primary">
              <div style="font-size: 13px">
                <el-tag size="small" effect="plain" style="margin-right: 6px">{{ actionLabel(log.actionType) }}</el-tag>
                <el-tag v-if="log.ticketNo" size="small" type="success" style="margin-right: 6px">工单 {{ log.ticketNo }}</el-tag>
                <strong>{{ log.operatorName }}</strong>
                <span v-if="log.toOwner"> → 分配给 {{ log.toOwner }}</span>
              </div>
              <div v-if="log.remark" style="font-size: 12px; color: #64748b; margin-top: 4px">{{ log.remark }}</div>
            </el-timeline-item>
          </el-timeline>
        </div>
      </template>
    </el-drawer>

    <!-- EasyExcel Batch Import Dialog -->
    <el-dialog v-model="importVisible" title="EasyExcel 资产批量导入" width="540px">
      <div style="margin-bottom: 14px; display: flex; justify-content: space-between; align-items: center">
        <span style="font-size: 13px; color: #475569">请先下载标准模板，按模板填写后上传（支持 .xlsx）</span>
        <el-button type="primary" link icon="Download" @click="downloadTemplate">下载标准模板</el-button>
      </div>
      <el-upload
        drag
        accept=".xlsx,.xls"
        :show-file-list="false"
        :http-request="handleImportExcel"
      >
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">将 Excel 文件拖到此处，或 <em>点击选择上传</em></div>
      </el-upload>

      <div v-if="importReport" class="import-report">
        <el-alert
          :title="`导入完成：共 ${importReport.total} 条，成功 ${importReport.successCount} 条，失败 ${importReport.failCount} 条`"
          :type="importReport.failCount === 0 ? 'success' : 'warning'"
          :closable="false"
          show-icon
        />
        <ul v-if="importReport.errors && importReport.errors.length > 0" class="error-list">
          <li v-for="(err, idx) in importReport.errors" :key="idx">{{ err }}</li>
        </ul>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { assetApi, userApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()
const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const userOptions = ref<any[]>([])
const lifecycleVisible = ref(false)
const activeAsset = ref<any>(null)
const assetLogs = ref<any[]>([])
const actionForm = reactive({ targetOwnerId: undefined as number | undefined, targetLocation: '', remark: '' })
const importVisible = ref(false)
const importReport = ref<any>(null)

const query = reactive({ current: 1, size: 10, keyword: '', category: '', status: '', scope: '' })
const dialogVisible = ref(false)
const editId = ref<number | null>(null)

const defaultForm = () => ({
  assetCode: '',
  assetName: '',
  category: 'SERVER',
  brandModel: '',
  serialNumber: '',
  location: '',
  status: 'IDLE',
  ownerId: undefined as number | undefined,
  department: '',
  purchaseDate: '',
  purchasePrice: 0,
  remark: ''
})

const form = reactive(defaultForm())

const categoryMap: Record<string, string> = {
  SERVER: '服务器',
  LAPTOP: '笔记本',
  NETWORK: '网络设备',
  MONITOR: '显示器',
  LICENSE: '软件许可'
}
const statusMap: Record<string, string> = {
  IDLE: '闲置',
  IN_USE: '使用中',
  MAINTENANCE: '维修中',
  SCRAPPED: '已报废'
}
const statusTag = (s: string) =>
  s === 'IN_USE' ? 'success' : s === 'IDLE' ? 'info' : s === 'MAINTENANCE' ? 'warning' : 'danger'

async function loadList() {
  loading.value = true
  try {
    const res = await assetApi.page(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function openForm(row?: any) {
  editId.value = row ? row.id : null
  Object.assign(form, defaultForm(), row || {})
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.assetCode || !form.assetName) {
    ElMessage.warning('请填写资产编号与名称')
    return
  }
  saving.value = true
  try {
    if (editId.value) {
      await assetApi.update(editId.value, form)
      ElMessage.success('资产已更新')
    } else {
      await assetApi.create(form)
      ElMessage.success('资产已新增')
    }
    dialogVisible.value = false
    loadList()
  } finally {
    saving.value = false
  }
}

async function handleDelete(id: number) {
  await assetApi.delete(id)
  ElMessage.success('已删除')
  loadList()
}

async function exportCsv() {
  const blob = await assetApi.exportCsv({
    keyword: query.keyword,
    category: query.category,
    status: query.status
  })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = 'nexops-assets.csv'
  a.click()
  URL.revokeObjectURL(url)
}

onMounted(async () => {
  loadList()
  userOptions.value = await userApi.options()
})

const actionMap: Record<string, string> = {
  PURCHASE: '入库登记',
  ASSIGN: '领用出库',
  TICKET_ASSIGN: '工单自动出库',
  RETURN: '归还入库',
  REPAIR: '登记送修',
  FINISH_REPAIR: '维修完成',
  SCRAP: '报废处置'
}
const actionLabel = (t: string) => actionMap[t] || t

async function openLifecycle(row: any) {
  activeAsset.value = row
  Object.assign(actionForm, { targetOwnerId: undefined, targetLocation: row.location || '', remark: '' })
  assetLogs.value = await assetApi.logs(row.id)
  lifecycleVisible.value = true
}

async function doAssetAction(actionType: string) {
  if (!activeAsset.value) return
  if (actionType === 'ASSIGN' && !actionForm.targetOwnerId) {
    ElMessage.warning('请选择领用人')
    return
  }
  const updated = await assetApi.action(activeAsset.value.id, {
    actionType,
    targetOwnerId: actionForm.targetOwnerId,
    targetLocation: actionForm.targetLocation,
    remark: actionForm.remark
  })
  ElMessage.success(`操作成功：${actionLabel(actionType)}`)
  activeAsset.value = updated
  actionForm.remark = ''
  assetLogs.value = await assetApi.logs(activeAsset.value.id)
  loadList()
}

function openImport() {
  importReport.value = null
  importVisible.value = true
}

async function downloadTemplate() {
  const blob = await assetApi.downloadTemplate()
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = 'nexops-asset-template.xlsx'
  a.click()
  URL.revokeObjectURL(url)
}

async function handleImportExcel(options: any) {
  importReport.value = await assetApi.importExcel(options.file)
  if (importReport.value.successCount > 0) {
    ElMessage.success(`成功导入 ${importReport.value.successCount} 条资产`)
    loadList()
  }
}
</script>

<style scoped>
.import-report {
  margin-top: 16px;
}
.error-list {
  margin: 10px 0 0;
  padding-left: 18px;
  font-size: 12px;
  color: #dc2626;
  max-height: 140px;
  overflow-y: auto;
}
.lifecycle-box {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid #eef2f7;
}
.section-title {
  font-size: 14px;
  font-weight: 600;
  color: #0f172a;
  margin-bottom: 12px;
}
.action-btns {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
