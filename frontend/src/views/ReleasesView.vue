<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-input
            v-model="query.keyword"
            placeholder="搜索单号 / 应用名 / 版本 / 申请人"
            clearable
            style="width: 250px"
            @keyup.enter="loadList"
          />
          <el-select v-model="query.env" placeholder="发布环境" clearable style="width: 120px" @change="loadList">
            <el-option label="生产 (PROD)" value="PROD" />
            <el-option label="预发 (STAGING)" value="STAGING" />
            <el-option label="测试 (TEST)" value="TEST" />
          </el-select>
          <el-select v-model="query.status" placeholder="审批状态" clearable style="width: 125px" @change="loadList">
            <el-option label="待审批" value="PENDING" />
            <el-option label="已通过" value="APPROVED" />
            <el-option label="已驳回" value="REJECTED" />
            <el-option label="已发布" value="DEPLOYED" />
            <el-option label="已回滚" value="ROLLBACK" />
          </el-select>
          <el-button type="primary" plain @click="loadList">查询</el-button>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'release:create'" type="primary" icon="Plus" @click="openCreate">提交发布申请</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" stripe>
        <el-table-column prop="releaseNo" label="发布单号" width="160" />
        <el-table-column prop="appName" label="应用服务" width="140" />
        <el-table-column prop="versionTag" label="版本号" width="100" />
        <el-table-column prop="env" label="环境" width="95">
          <template #default="{ row }">
            <el-tag :type="row.env === 'PROD' ? 'danger' : row.env === 'STAGING' ? 'warning' : 'info'" size="small">
              {{ row.env }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="95">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="applicantName" label="申请人" width="90" />
        <el-table-column prop="approverName" label="审批人" width="90">
          <template #default="{ row }">{{ row.approverName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="changeSummary" label="变更内容" min-width="180" show-overflow-tooltip />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'PENDING'"
              v-perm="'release:approve'"
              link
              type="primary"
              @click="openApprove(row)"
            >
              审批
            </el-button>
            <el-popconfirm
              v-if="row.status === 'APPROVED'"
              title="确认该版本已完成上线？"
              @confirm="handleDeploy(row.id, false)"
            >
              <template #reference>
                <el-button v-perm="'release:create'" link type="success">确认上线</el-button>
              </template>
            </el-popconfirm>
            <el-popconfirm
              v-if="row.status === 'DEPLOYED'"
              title="确认执行紧急回滚标记？"
              @confirm="handleDeploy(row.id, true)"
            >
              <template #reference>
                <el-button v-perm="'release:create'" link type="danger">紧急回滚</el-button>
              </template>
            </el-popconfirm>
            <el-button link type="info" @click="openDetail(row)">详情</el-button>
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

    <!-- 提交发布申请弹窗 -->
    <el-dialog v-model="createVisible" title="提交生产变更发布申请" width="560px">
      <el-form :model="createForm" label-width="90px">
        <el-form-item label="应用名称" required>
          <el-input v-model="createForm.appName" placeholder="如 nexops-admin" />
        </el-form-item>
        <el-form-item label="发布版本" required>
          <el-input v-model="createForm.versionTag" placeholder="如 v1.6.0" />
        </el-form-item>
        <el-form-item label="目标环境">
          <el-radio-group v-model="createForm.env">
            <el-radio-button value="TEST">TEST</el-radio-button>
            <el-radio-button value="STAGING">STAGING</el-radio-button>
            <el-radio-button value="PROD">PROD（生产）</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="变更说明" required>
          <el-input v-model="createForm.changeSummary" type="textarea" :rows="3" placeholder="简述本次上线功能与影响范围" />
        </el-form-item>
        <el-form-item label="回滚预案" required>
          <el-input v-model="createForm.rollbackPlan" type="textarea" :rows="2" placeholder="如：切换回上个 Docker 镜像并回滚配置" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">提交审批</el-button>
      </template>
    </el-dialog>

    <!-- 审批弹窗 -->
    <el-dialog v-model="approveVisible" title="审批发布申请单" width="480px">
      <template v-if="activeRow">
        <el-descriptions :column="1" border size="small" style="margin-bottom: 14px">
          <el-descriptions-item label="发布单号">{{ activeRow.releaseNo }}</el-descriptions-item>
          <el-descriptions-item label="应用与版本">{{ activeRow.appName }} {{ activeRow.versionTag }} ({{ activeRow.env }})</el-descriptions-item>
          <el-descriptions-item label="变更说明">{{ activeRow.changeSummary }}</el-descriptions-item>
          <el-descriptions-item label="回滚预案">{{ activeRow.rollbackPlan }}</el-descriptions-item>
        </el-descriptions>
        <el-input v-model="approveComment" type="textarea" :rows="3" placeholder="填写审批意见（驳回时必填原因）" />
      </template>
      <template #footer>
        <el-button type="danger" plain @click="submitApprove(false)">驳回申请</el-button>
        <el-button type="primary" @click="submitApprove(true)">批准通过</el-button>
      </template>
    </el-dialog>

    <!-- 详情弹窗 -->
    <el-dialog v-model="detailVisible" title="发布单详情" width="540px">
      <el-descriptions v-if="activeRow" :column="2" border size="small">
        <el-descriptions-item label="发布单号">{{ activeRow.releaseNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusTag(activeRow.status)" size="small">{{ statusLabel(activeRow.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="应用名称">{{ activeRow.appName }}</el-descriptions-item>
        <el-descriptions-item label="版本号">{{ activeRow.versionTag }}</el-descriptions-item>
        <el-descriptions-item label="申请人">{{ activeRow.applicantName }}</el-descriptions-item>
        <el-descriptions-item label="审批人">{{ activeRow.approverName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="变更说明" :span="2">{{ activeRow.changeSummary }}</el-descriptions-item>
        <el-descriptions-item label="回滚预案" :span="2">{{ activeRow.rollbackPlan }}</el-descriptions-item>
        <el-descriptions-item v-if="activeRow.approveComment" label="审批意见" :span="2">
          {{ activeRow.approveComment }}
        </el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { releaseApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ current: 1, size: 10, keyword: '', status: '', env: '' })

const createVisible = ref(false)
const createForm = reactive({ appName: '', versionTag: '', env: 'PROD', changeSummary: '', rollbackPlan: '' })

const approveVisible = ref(false)
const detailVisible = ref(false)
const activeRow = ref<any>(null)
const approveComment = ref('')

const statusMap: Record<string, string> = {
  PENDING: '待审批',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  DEPLOYED: '已发布',
  ROLLBACK: '已回滚'
}
const statusLabel = (s: string) => statusMap[s] || s
const statusTag = (s: string) =>
  s === 'PENDING' ? 'warning' : s === 'APPROVED' ? 'primary' : s === 'DEPLOYED' ? 'success' : 'danger'

async function loadList() {
  loading.value = true
  try {
    const res = await releaseApi.page(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(createForm, { appName: '', versionTag: '', env: 'PROD', changeSummary: '', rollbackPlan: '' })
  createVisible.value = true
}

async function submitCreate() {
  if (!createForm.appName || !createForm.versionTag || !createForm.changeSummary || !createForm.rollbackPlan) {
    ElMessage.warning('请完整填写必填项')
    return
  }
  saving.value = true
  try {
    await releaseApi.create(createForm)
    ElMessage.success('发布申请已提交，已通知管理员审批')
    createVisible.value = false
    loadList()
  } finally {
    saving.value = false
  }
}

function openApprove(row: any) {
  activeRow.value = row
  approveComment.value = ''
  approveVisible.value = true
}

async function submitApprove(approved: boolean) {
  if (!activeRow.value) return
  if (!approved && !approveComment.value.trim()) {
    ElMessage.warning('驳回时请填写原因')
    return
  }
  await releaseApi.approve(activeRow.value.id, approved, approveComment.value.trim())
  ElMessage.success(approved ? '已批准发布申请' : '已驳回发布申请')
  approveVisible.value = false
  loadList()
}

async function handleDeploy(id: number, rollback: boolean) {
  await releaseApi.deploy(id, rollback)
  ElMessage.success(rollback ? '已标记为紧急回滚' : '已确认上线发布')
  loadList()
}

function openDetail(row: any) {
  activeRow.value = row
  detailVisible.value = true
}

onMounted(loadList)
</script>