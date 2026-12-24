<template>
  <div class="probes-page">
    <!-- 顶部 4 张统计卡片 -->
    <el-row :gutter="16" class="stat-row">
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-label">监控服务总数</div>
          <div class="stat-value">{{ stats.total }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-label">正常 (UP)</div>
          <div class="stat-value up">{{ stats.up }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-label">异常 (DOWN)</div>
          <div class="stat-value down">{{ stats.down }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-label">未探测 (UNKNOWN)</div>
          <div class="stat-value unknown">{{ stats.unknown }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never">
      <!-- 搜索与操作栏 -->
      <div class="toolbar">
        <div class="filters">
          <el-input
            v-model="query.keyword"
            placeholder="搜索服务名或 URL"
            clearable
            style="width: 220px"
            @keyup.enter="handleSearch"
          />
          <el-select v-model="query.env" placeholder="全部环境" clearable style="width: 130px" @change="handleSearch">
            <el-option label="PROD" value="PROD" />
            <el-option label="STAGING" value="STAGING" />
            <el-option label="DEV" value="DEV" />
          </el-select>
          <el-select v-model="query.lastStatus" placeholder="全部状态" clearable style="width: 130px" @change="handleSearch">
            <el-option label="UP" value="UP" />
            <el-option label="DOWN" value="DOWN" />
            <el-option label="UNKNOWN" value="UNKNOWN" />
          </el-select>
          <el-button type="primary" @click="handleSearch">查询</el-button>
        </div>

        <div class="actions">
          <el-button
            v-perm="'probe:manage'"
            type="warning"
            :loading="checkingAll"
            @click="handleCheckAll"
          >
            一键并发探测
          </el-button>
          <el-button v-perm="'probe:manage'" type="primary" @click="openDialog()">新增服务</el-button>
        </div>
      </div>

      <!-- 列表表格 -->
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="serviceName" label="服务名称" min-width="150" />
        <el-table-column prop="env" label="环境" width="100">
          <template #default="{ row }">
            <el-tag :type="row.env === 'PROD' ? 'danger' : row.env === 'STAGING' ? 'warning' : 'info'" size="small">
              {{ row.env }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="targetUrl" label="探测地址" min-width="230" show-overflow-tooltip />
        <el-table-column prop="lastStatus" label="健康状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.lastStatus === 'UP' ? 'success' : row.lastStatus === 'DOWN' ? 'danger' : 'info'">
              {{ row.lastStatus }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="lastHttpCode" label="HTTP码" width="90">
          <template #default="{ row }">{{ row.lastHttpCode ?? '-' }}</template>
        </el-table-column>
        <el-table-column prop="lastLatencyMs" label="耗时" width="95">
          <template #default="{ row }">
            {{ row.lastLatencyMs != null ? `${row.lastLatencyMs} ms` : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="lastError" label="异常信息" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.lastError || '-' }}</template>
        </el-table-column>
        <el-table-column prop="lastCheckTime" label="最近探测时间" width="170">
          <template #default="{ row }">{{ row.lastCheckTime ? row.lastCheckTime.replace('T', ' ') : '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button
              v-perm="'probe:manage'"
              link
              type="success"
              :loading="checkingId === row.id"
              @click="handleCheckOne(row)"
            >
              立即探测
            </el-button>
            <el-button v-perm="'probe:manage'" link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-popconfirm title="确认删除该拨测项？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button v-perm="'probe:manage'" link type="danger">删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="total"
          :page-size="query.size"
          :current-page="query.current"
          @current-change="(p: number) => { query.current = p; loadData() }"
        />
      </div>
    </el-card>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑拨测服务' : '新增拨测服务'" width="520px">
      <el-form :model="form" label-width="95px">
        <el-form-item label="服务名称" required>
          <el-input v-model="form.serviceName" placeholder="例如：订单中心网关" />
        </el-form-item>
        <el-form-item label="所属环境">
          <el-select v-model="form.env" style="width: 100%">
            <el-option label="PROD" value="PROD" />
            <el-option label="STAGING" value="STAGING" />
            <el-option label="DEV" value="DEV" />
          </el-select>
        </el-form-item>
        <el-form-item label="探测地址" required>
          <el-input v-model="form.targetUrl" placeholder="http://127.0.0.1:8080/v3/api-docs" />
        </el-form-item>
        <el-form-item label="超时(ms)">
          <el-input-number v-model="form.timeoutMs" :min="500" :max="10000" :step="500" />
        </el-form-item>
        <el-form-item label="启用状态">
          <el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { probeApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const checkingAll = ref(false)
const checkingId = ref<number | null>(null)
const list = ref<any[]>([])
const total = ref(0)

const query = reactive({
  current: 1,
  size: 10,
  keyword: '',
  env: '',
  lastStatus: '',
})

const dialogVisible = ref(false)
const form = reactive({
  id: null as number | null,
  serviceName: '',
  env: 'PROD',
  targetUrl: '',
  timeoutMs: 3000,
  enabled: 1,
})

const stats = computed(() => {
  const up = list.value.filter((i) => i.lastStatus === 'UP').length
  const down = list.value.filter((i) => i.lastStatus === 'DOWN').length
  const unknown = list.value.filter((i) => i.lastStatus === 'UNKNOWN').length
  return { total: total.value, up, down, unknown }
})

const loadData = async () => {
  loading.value = true
  try {
    const res = await probeApi.page(query)
    list.value = res.records || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.current = 1
  loadData()
}

const openDialog = (row?: any) => {
  if (row) {
    Object.assign(form, {
      id: row.id,
      serviceName: row.serviceName,
      env: row.env,
      targetUrl: row.targetUrl,
      timeoutMs: row.timeoutMs || 3000,
      enabled: row.enabled ?? 1,
    })
  } else {
    Object.assign(form, {
      id: null,
      serviceName: '',
      env: 'PROD',
      targetUrl: '',
      timeoutMs: 3000,
      enabled: 1,
    })
  }
  dialogVisible.value = true
}

const handleSubmit = async () => {
  saving.value = true
  try {
    if (form.id) {
      await probeApi.update(form.id, form)
      ElMessage.success('更新成功')
    } else {
      await probeApi.create(form)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

const handleDelete = async (id: number) => {
  await probeApi.remove(id)
  ElMessage.success('已删除')
  loadData()
}

const handleCheckOne = async (row: any) => {
  checkingId.value = row.id
  try {
    const p: any = await probeApi.checkOne(row.id)
    if (p.lastStatus === 'UP') {
      ElMessage.success(`${p.serviceName} 正常（${p.lastLatencyMs}ms）`)
    } else {
      ElMessage.error(`${p.serviceName} 异常：${p.lastError}`)
    }
    loadData()
  } finally {
    checkingId.value = null
  }
}

const handleCheckAll = async () => {
  checkingAll.value = true
  try {
    const d: any = await probeApi.checkAll()
    ElMessage.success(
      `并发探测完成：共 ${d.total} 项，正常 ${d.upCount}，异常 ${d.downCount}，总耗时 ${d.totalCostMs}ms`
    )
    loadData()
  } finally {
    checkingAll.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.stat-row {
  margin-bottom: 16px;
}
.stat-card {
  text-align: center;
}
.stat-label {
  font-size: 13px;
  color: #6b7280;
  margin-bottom: 6px;
}
.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: #111827;
}
.stat-value.up {
  color: #10b981;
}
.stat-value.down {
  color: #ef4444;
}
.stat-value.unknown {
  color: #9ca3af;
}
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
  flex-wrap: wrap;
  gap: 10px;
}
.filters,
.actions {
  display: flex;
  gap: 10px;
  align-items: center;
}
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>