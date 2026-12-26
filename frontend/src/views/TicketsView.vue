<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-radio-group v-model="query.scope" @change="loadList">
            <el-radio-button value="">全部工单</el-radio-button>
            <el-radio-button value="mine">我提交的</el-radio-button>
            <el-radio-button value="assigned">指派给我的</el-radio-button>
          </el-radio-group>
          <el-input v-model="query.keyword" placeholder="搜索工单号 / 标题 / 申请人" clearable style="width: 220px" @keyup.enter="loadList" />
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
        <el-table-column prop="title" label="工单标题" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag v-if="row.overdue === 1 && row.status !== 'CLOSED' && row.status !== 'REJECTED'" type="danger" effect="dark" size="small" style="margin-right: 6px">
              SLA 超时
            </el-tag>
            <span>{{ row.title }}</span>
          </template>
        </el-table-column>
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
          <el-descriptions-item label="SLA 时限">
            {{ currentDetail.ticket.slaHours }} 小时
            <el-tag v-if="currentDetail.ticket.overdue === 1" type="danger" size="small" style="margin-left: 6px">已超时</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="工单标题" :span="2">{{ currentDetail.ticket.title }}</el-descriptions-item>
          <el-descriptions-item label="详细描述" :span="2">{{ currentDetail.ticket.description }}</el-descriptions-item>
          <el-descriptions-item v-if="currentDetail.ticket.resolution" label="处理方案" :span="2">
            {{ currentDetail.ticket.resolution }}
          </el-descriptions-item>
          <el-descriptions-item v-if="currentDetail.ticket.rating" label="验收满意度" :span="2">
            <div style="display: flex; align-items: center; gap: 10px">
              <el-rate :model-value="currentDetail.ticket.rating" disabled />
              <span v-if="currentDetail.ticket.feedback" style="color: #475569">{{ currentDetail.ticket.feedback }}</span>
            </div>
          </el-descriptions-item>
        </el-descriptions>

        <div style="margin-top: 12px; display: flex; justify-content: flex-end">
          <el-button type="primary" plain size="small" @click="triggerAiDiagnose">
            <el-icon style="margin-right: 4px"><MagicStick /></el-icon>
            AI 智能诊断该工单
          </el-button>
        </div>

        <!-- Requester Acceptance & Rating Box -->
        <div
          v-if="currentDetail.ticket.status === 'RESOLVED' && (currentDetail.ticket.requesterId === authStore.user?.id || authStore.user?.roles?.includes('ADMIN'))"
          class="accept-box"
        >
          <div class="section-title">申请人验收与满意度评价</div>
          <el-form :model="acceptForm" label-width="76px" size="small">
            <el-form-item label="满意度">
              <el-rate v-model="acceptForm.rating" show-text :texts="['极差', '较差', '一般', '满意', '非常满意']" />
            </el-form-item>
            <el-form-item label="评价/原因">
              <el-input v-model="acceptForm.feedback" placeholder="满意可直接验收关闭；若问题未解决请填写打回原因" />
            </el-form-item>
          </el-form>
          <div class="transition-btns">
            <el-button type="success" size="small" @click="submitAccept(true)">确认验收并关闭</el-button>
            <el-button type="danger" plain size="small" @click="submitAccept(false)">未解决，打回重做</el-button>
          </div>
        </div>

        <!-- One-click convert resolved/closed ticket to Knowledge Base -->
        <div
          v-if="authStore.hasPerm('kb:edit') && (currentDetail.ticket.status === 'RESOLVED' || currentDetail.ticket.status === 'CLOSED')"
          style="margin-top: 14px; display: flex; justify-content: flex-end"
        >
          <el-button type="success" plain size="small" icon="Reading" @click="convertToKb">
            一键沉淀到运维知识库
          </el-button>
        </div>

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

        <!-- Attachments -->
        <div class="timeline-box">
          <div class="section-header-flex">
            <span class="section-title" style="margin-bottom: 0">工单附件与截图</span>
            <el-upload :show-file-list="false" :http-request="handleUploadAttachment">
              <el-button size="small" type="primary" plain icon="Upload">上传附件</el-button>
            </el-upload>
          </div>
          <div v-if="currentDetail.attachments && currentDetail.attachments.length > 0" class="attachment-list">
            <div v-for="att in currentDetail.attachments" :key="att.id" class="attachment-item">
              <div class="att-info">
                <span class="att-name">{{ att.fileName }}</span>
                <span class="att-meta">{{ (att.fileSize / 1024).toFixed(1) }} KB · {{ att.uploaderName }}</span>
              </div>
              <el-button link type="primary" size="small" @click="downloadAtt(att)">下载</el-button>
            </div>
          </div>
          <div v-else class="empty-tip">暂无附件，可上传报错截图或日志文件（支持 png/jpg/pdf/txt/log/zip，最大 10MB）</div>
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
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { assetApi, kbApi, ticketApi, userApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()
const loading = ref(false)
const submitting = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const userOptions = ref<any[]>([])
const assetOptions = ref<any[]>([])

const query = reactive({ current: 1, size: 10, keyword: '', status: '', priority: '', scope: '' })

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
const acceptForm = reactive({ rating: 5, feedback: '' })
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
  acceptForm.rating = 5
  acceptForm.feedback = ''
  detailVisible.value = true
}

async function submitAccept(approved: boolean) {
  if (!currentDetail.value) return
  await ticketApi.accept(currentDetail.value.ticket.id, {
    approved,
    rating: acceptForm.rating,
    feedback: acceptForm.feedback
  })
  ElMessage.success(approved ? '已确认验收并关闭工单' : '已打回处理人重新排查')
  await openDetail(currentDetail.value.ticket.id)
  loadList()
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

async function handleUploadAttachment(options: any) {
  if (!currentDetail.value) return
  await ticketApi.uploadAttachment(currentDetail.value.ticket.id, options.file)
  ElMessage.success('附件上传成功')
  await openDetail(currentDetail.value.ticket.id)
}

async function downloadAtt(att: any) {
  const blob = await ticketApi.downloadAttachment(att.id)
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = att.fileName
  a.click()
  URL.revokeObjectURL(url)
}

async function convertToKb() {
  if (!currentDetail.value) return
  await kbApi.fromTicket(currentDetail.value.ticket.id)
  ElMessage.success('已沉淀到运维知识库，即将前往查看')
  detailVisible.value = false
  router.push('/kb')
}

function triggerAiDiagnose() {
  if (!currentDetail.value?.ticket) return
  const t = currentDetail.value.ticket
  window.dispatchEvent(
    new CustomEvent('nexops:ai-diagnose', {
      detail: {
        question: `请诊断工单 ${t.ticketNo}（${t.title}）并给出排查方案`,
        ticketId: t.id
      }
    })
  )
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
.accept-box {
  margin-top: 16px;
  padding: 14px 16px;
  background: #f0fdf4;
  border: 1px solid #bbf7d0;
  border-radius: 10px;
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
.section-header-flex {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
}
.attachment-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.attachment-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 12px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
}
.att-info {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.att-name {
  font-size: 13px;
  font-weight: 500;
  color: #0f172a;
}
.att-meta {
  font-size: 11px;
  color: #64748b;
}
.empty-tip {
  font-size: 12px;
  color: #94a3b8;
}
</style>
