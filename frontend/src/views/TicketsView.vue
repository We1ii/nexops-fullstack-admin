<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-input v-model="query.keyword" placeholder="搜索工单号 / 标题 / 申请人" clearable style="width: 240px" @keyup.enter="loadList" />
          <el-select v-model="query.status" placeholder="状态" clearable style="width: 130px" @change="loadList">
            <el-option label="待接单" value="OPEN" />
            <el-option label="处理中" value="IN_PROGRESS" />
            <el-option label="待验收" value="RESOLVED" />
            <el-option label="已关闭" value="CLOSED" />
            <el-option label="已驳回" value="REJECTED" />
          </el-select>
          <el-select v-model="query.priority" placeholder="优先级" clearable style="width: 120px" @change="loadList">
            <el-option label="紧急" value="URGENT" />
            <el-option label="高" value="HIGH" />
            <el-option label="中" value="MEDIUM" />
            <el-option label="低" value="LOW" />
          </el-select>
          <el-button type="primary" plain @click="loadList">查询</el-button>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'ticket:create'" type="primary" icon="Plus" @click="openCreate">新建工单</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" stripe>
        <el-table-column prop="ticketNo" label="工单编号" width="155" />
        <el-table-column prop="title" label="工单标题" min-width="200" show-overflow-tooltip />
        <el-table-column prop="category" label="类型" width="110">
          <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
        </el-table-column>
        <el-table-column prop="priority" label="优先级" width="90">
          <template #default="{ row }">
            <el-tag :type="priorityTag(row.priority)" size="small">{{ row.priority }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="requesterName" label="申请人" width="95" />
        <el-table-column prop="assigneeName" label="处理人" width="95">
          <template #default="{ row }">{{ row.assigneeName || '未指派' }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="170" />
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row.id)">详情与流转</el-button>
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

    <!-- Create Ticket Dialog -->
    <el-dialog v-model="createVisible" title="新建运维工单" width="560px">
      <el-form :model="createForm" label-width="90px">
        <el-form-item label="工单标题" required>
          <el-input v-model="createForm.title" placeholder="请简述问题或需求" />
        </el-form-item>
        <el-form-item label="工单类型" required>
          <el-select v-model="createForm.category" style="width: 100%">
            <el-option label="故障报修 (INCIDENT)" value="INCIDENT" />
            <el-option label="变更发布 (CHANGE)" value="CHANGE" />
            <el-option label="资产申领 (ASSET_REQUEST)" value="ASSET_REQUEST" />
            <el-option label="权限申请 (ACCESS)" value="ACCESS" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级" required>
          <el-radio-group v-model="createForm.priority">
            <el-radio-button value="LOW">低</el-radio-button>
            <el-radio-button value="MEDIUM">中</el-radio-button>
            <el-radio-button value="HIGH">高</el-radio-button>
            <el-radio-button value="URGENT">紧急</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="关联资产">
          <el-select v-model="createForm.assetId" clearable filterable placeholder="可选关联 IT 资产" style="width: 100%">
            <el-option v-for="a in assetOptions" :key="a.id" :label="`${a.assetCode} - ${a.assetName}`" :value="a.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="指派处理人">
          <el-select v-model="createForm.assigneeId" clearable placeholder="留空则进入公共工单池" style="width: 100%">
            <el-option v-for="u in userOptions" :key="u.id" :label="`${u.nickname} (${u.department || ''})`" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="详细描述" required>
          <el-input v-model="createForm.description" type="textarea" :rows="4" placeholder="请提供复现步骤、资产位置或审批依据" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCreate">提交工单</el-button>
      </template>
    </el-dialog>

    <!-- Ticket Detail & Workflow Drawer -->
    <el-drawer v-model="detailVisible" title="工单详情与状态流转" size="560px">
      <template v-if="currentDetail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="工单编号">{{ currentDetail.ticket.ticketNo }}</el-descriptions-item>
          <el-descriptions-item label="当前状态">
            <el-tag :type="statusTag(currentDetail.ticket.status)" size="small">
              {{ statusLabel(currentDetail.ticket.status) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="申请人">{{ currentDetail.ticket.requesterName }}</el-descriptions-item>
          <el-descriptions-item label="处理人">{{ currentDetail.ticket.assigneeName || '未指派' }}</el-descriptions-item>
          <el-descriptions-item label="关联资产">{{ currentDetail.ticket.assetCode || '无' }}</el-descriptions-item>
          <el-descriptions-item label="SLA 时限">{{ currentDetail.ticket.slaHours }} 小时</el-descriptions-item>
          <el-descriptions-item label="工单标题" :span="2">{{ currentDetail.ticket.title }}</el-descriptions-item>
          <el-descriptions-item label="详细描述" :span="2">{{ currentDetail.ticket.description }}</el-descriptions-item>
          <el-descriptions-item v-if="currentDetail.ticket.resolution" label="处理方案" :span="2">
            {{ currentDetail.ticket.resolution }}
          </el-descriptions-item>
        </el-descriptions>

        <!-- State Machine Actions -->
        <div v-if="authStore.hasPerm('ticket:handle') && currentDetail.nextStatuses.length > 0" class="transition-box">
          <div class="section-title">状态流转操作</div>
          <el-form :model="transForm" label-width="76px" size="small">
            <el-form-item label="处理人">
              <el-select v-model="transForm.assigneeId" clearable placeholder="保持当前或改派" style="width: 100%">
                <el-option v-for="u in userOptions" :key="u.id" :label="u.nickname" :value="u.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="处理方案">
              <el-input v-model="transForm.resolution" placeholder="解决/关闭时可填写最终方案" />
            </el-form-item>
            <el-form-item label="流转备注">
              <el-input v-model="transForm.comment" placeholder="记录流转说明" />
            </el-form-item>
          </el-form>
          <div class="transition-btns">
            <el-button
              v-for="nextStatus in currentDetail.nextStatuses"
              :key="nextStatus"
              :type="nextStatus === 'REJECTED' ? 'danger' : 'primary'"
              size="small"
              @click="doTransition(nextStatus)"
            >
              流转至：{{ statusLabel(nextStatus) }}
            </el-button>
          </div>
        </div>

        <!-- Timeline -->
        <div class="timeline-box">
          <div class="section-title">处理时间线与评论</div>
          <el-timeline>
            <el-timeline-item
              v-for="c in currentDetail.comments"
              :key="c.id"
              :timestamp="c.createTime"
              :type="c.actionType === 'STATUS_CHANGE' ? 'primary' : 'info'"
            >
              <strong>{{ c.authorName }}</strong>：{{ c.content }}
            </el-timeline-item>
          </el-timeline>

          <div class="comment-input">
            <el-input v-model="commentText" placeholder="输入评论或补充说明..." @keyup.enter="submitComment" />
            <el-button type="primary" @click="submitComment">发送</el-button>
          </div>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { assetApi, ticketApi, userApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const authStore = useAuthStore()
const loading = ref(false)
const submitting = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const userOptions = ref<any[]>([])
const assetOptions = ref<any[]>([])

const query = reactive({ current: 1, size: 10, keyword: '', status: '', priority: '' })

const createVisible = ref(false)
const createForm = reactive({
  title: '',
  category: 'INCIDENT',
  priority: 'MEDIUM',
  assetId: undefined as number | undefined,
  assigneeId: undefined as number | undefined,
  description: ''
})

const detailVisible = ref(false)
const currentDetail = ref<any>(null)
const transForm = reactive({ assigneeId: undefined as number | undefined, resolution: '', comment: '' })
const commentText = ref('')

const statusMap: Record<string, string> = {
  OPEN: '待接单',
  IN_PROGRESS: '处理中',
  RESOLVED: '待验收',
  CLOSED: '已关闭',
  REJECTED: '已驳回'
}
const categoryMap: Record<string, string> = {
  INCIDENT: '故障报修',
  CHANGE: '变更发布',
  ASSET_REQUEST: '资产申领',
  ACCESS: '权限申请'
}

const statusLabel = (s: string) => statusMap[s] || s
const categoryLabel = (c: string) => categoryMap[c] || c
const statusTag = (s: string) =>
  s === 'OPEN' ? 'warning' : s === 'IN_PROGRESS' ? 'primary' : s === 'RESOLVED' ? 'success' : s === 'REJECTED' ? 'danger' : 'info'
const priorityTag = (p: string) =>
  p === 'URGENT' ? 'danger' : p === 'HIGH' ? 'warning' : p === 'MEDIUM' ? 'primary' : 'info'

async function loadList() {
  loading.value = true
  try {
    const res = await ticketApi.page(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  const [users, assets] = await Promise.all([userApi.options(), assetApi.options()])
  userOptions.value = users
  assetOptions.value = assets
}

function openCreate() {
  Object.assign(createForm, {
    title: '',
    category: 'INCIDENT',
    priority: 'MEDIUM',
    assetId: undefined,
    assigneeId: undefined,
    description: ''
  })
  createVisible.value = true
}

async function submitCreate() {
  if (!createForm.title || !createForm.description) {
    ElMessage.warning('请填写工单标题和详细描述')
    return
  }
  submitting.value = true
  try {
    await ticketApi.create(createForm)
    ElMessage.success('工单已创建')
    createVisible.value = false
    loadList()
  } finally {
    submitting.value = false
  }
}

async function openDetail(id: number) {
  currentDetail.value = await ticketApi.detail(id)
  transForm.assigneeId = currentDetail.value.ticket.assigneeId || undefined
  transForm.resolution = currentDetail.value.ticket.resolution || ''
  transForm.comment = ''
  detailVisible.value = true
}

async function doTransition(targetStatus: string) {
  if (!currentDetail.value) return
  await ticketApi.transition(currentDetail.value.ticket.id, {
    targetStatus,
    assigneeId: transForm.assigneeId,
    resolution: transForm.resolution,
    comment: transForm.comment
  })
  ElMessage.success(`已流转至 ${statusLabel(targetStatus)}`)
  await openDetail(currentDetail.value.ticket.id)
  loadList()
}

async function submitComment() {
  if (!commentText.value.trim() || !currentDetail.value) return
  await ticketApi.addComment(currentDetail.value.ticket.id, commentText.value.trim())
  commentText.value = ''
  await openDetail(currentDetail.value.ticket.id)
}

onMounted(() => {
  loadList()
  loadOptions()
})
</script>

<style scoped>
.transition-box, .timeline-box {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid #eef2f7;
}
.section-title {
  font-size: 14px;
  font-weight: 600;
  color: #0f172a;
  margin-bottom: 12px;
}
.transition-btns {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.comment-input {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}
</style>
