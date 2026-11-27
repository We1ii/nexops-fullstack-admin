<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-input v-model="query.keyword" placeholder="搜索编号 / 名称 / 型号 / 负责人" clearable style="width: 240px" @keyup.enter="loadList" />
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
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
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
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { assetApi, userApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const userOptions = ref<any[]>([])

const query = reactive({ current: 1, size: 10, keyword: '', category: '', status: '' })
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
</script>
