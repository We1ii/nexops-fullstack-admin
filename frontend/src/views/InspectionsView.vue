<template>
  <div class="page-container">
    <!-- 顶部 3 个统计小卡片 -->
    <div class="stats-grid">
      <div class="stat-card">
        <div class="stat-label">累计巡检次数</div>
        <div class="stat-val">{{ stats.total }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">运行正常</div>
        <div class="stat-val text-green">{{ stats.normalCount }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">异常告警</div>
        <div class="stat-val text-red">{{ stats.abnormalCount }}</div>
      </div>
    </div>

    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-input
            v-model="query.keyword"
            placeholder="搜索资产编号 / 名称 / 巡检人"
            clearable
            style="width: 240px"
            @keyup.enter="loadList"
          />
          <el-select v-model="query.result" placeholder="巡检结果" clearable style="width: 130px" @change="loadList">
            <el-option label="正常 (NORMAL)" value="NORMAL" />
            <el-option label="异常 (ABNORMAL)" value="ABNORMAL" />
          </el-select>
          <el-button type="primary" plain @click="loadList">查询</el-button>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'inspect:edit'" type="primary" icon="Plus" @click="openForm">提交巡检打卡</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" stripe>
        <el-table-column prop="assetCode" label="资产编号" width="140" />
        <el-table-column prop="assetName" label="资产名称" min-width="160" show-overflow-tooltip />
        <el-table-column label="CPU" width="110">
          <template #default="{ row }">
            <el-progress :percentage="row.cpuUsage" :status="row.cpuUsage >= 80 ? 'exception' : ''" />
          </template>
        </el-table-column>
        <el-table-column label="内存" width="110">
          <template #default="{ row }">
            <el-progress :percentage="row.memUsage" :status="row.memUsage >= 80 ? 'exception' : ''" />
          </template>
        </el-table-column>
        <el-table-column label="磁盘" width="110">
          <template #default="{ row }">
            <el-progress :percentage="row.diskUsage" :status="row.diskUsage >= 80 ? 'exception' : ''" />
          </template>
        </el-table-column>
        <el-table-column prop="result" label="巡检结果" width="95">
          <template #default="{ row }">
            <el-tag :type="row.result === 'ABNORMAL' ? 'danger' : 'success'" size="small">
              {{ row.result === 'ABNORMAL' ? '异常' : '正常' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="ticketNo" label="关联故障工单" width="150">
          <template #default="{ row }">
            <el-tag
              v-if="row.ticketNo"
              type="warning"
              size="small"
              style="cursor: pointer"
              @click="router.push('/tickets')"
            >
              {{ row.ticketNo }}
            </el-tag>
            <span v-else style="color: #94a3b8">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="inspectorName" label="巡检人" width="90" />
        <el-table-column prop="inspectTime" label="巡检时间" width="165" />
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

    <!-- 提交巡检打卡弹窗 -->
    <el-dialog v-model="dialogVisible" title="提交设备巡检打卡" width="540px">
      <el-form :model="form" label-width="105px">
        <el-form-item label="巡检资产" required>
          <el-select v-model="form.assetId" filterable placeholder="选择巡检设备" style="width: 100%">
            <el-option v-for="a in assetOptions" :key="a.id" :label="`${a.assetCode} - ${a.assetName}`" :value="a.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="CPU 使用率">
          <el-slider v-model="form.cpuUsage" show-input />
        </el-form-item>
        <el-form-item label="内存使用率">
          <el-slider v-model="form.memUsage" show-input />
        </el-form-item>
        <el-form-item label="磁盘使用率">
          <el-slider v-model="form.diskUsage" show-input />
        </el-form-item>
        <el-form-item label="巡检结果" required>
          <el-radio-group v-model="form.result">
            <el-radio-button value="NORMAL">运行正常</el-radio-button>
            <el-radio-button value="ABNORMAL">发现异常</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.result === 'ABNORMAL'" label="自动创建工单">
          <el-switch v-model="form.autoCreateTicket" active-text="自动生成 HIGH 优先级故障工单" />
        </el-form-item>
        <el-form-item label="巡检备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="记录温度、日志告警或异常详情..." />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">提交打卡</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { assetApi, inspectionApi } from '@/api'

const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const assetOptions = ref<any[]>([])
const stats = reactive({ total: 0, normalCount: 0, abnormalCount: 0 })
const query = reactive({ current: 1, size: 10, keyword: '', result: '' })

const dialogVisible = ref(false)
const form = reactive({
  assetId: undefined as number | undefined,
  cpuUsage: 35,
  memUsage: 48,
  diskUsage: 52,
  result: 'NORMAL',
  autoCreateTicket: true,
  remark: ''
})

async function loadStats() {
  Object.assign(stats, await inspectionApi.stats())
}

async function loadList() {
  loading.value = true
  try {
    const res = await inspectionApi.page(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function openForm() {
  Object.assign(form, {
    assetId: undefined,
    cpuUsage: 35,
    memUsage: 48,
    diskUsage: 52,
    result: 'NORMAL',
    autoCreateTicket: true,
    remark: ''
  })
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!form.assetId) {
    ElMessage.warning('请选择巡检资产')
    return
  }
  saving.value = true
  try {
    const res = await inspectionApi.submit(form)
    ElMessage.success(res.ticketNo ? `巡检已提交，并自动生成故障工单 ${res.ticketNo}` : '巡检打卡成功')
    dialogVisible.value = false
    loadList()
    loadStats()
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  loadStats()
  loadList()
  assetOptions.value = await assetApi.options()
})
</script>

<style scoped>
.stats-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
}
.stat-card {
  background: #ffffff;
  border-radius: 12px;
  padding: 18px 20px;
  border: 1px solid #eef2f7;
}
.stat-label {
  font-size: 13px;
  color: #64748b;
  margin-bottom: 8px;
}
.stat-val {
  font-size: 26px;
  font-weight: 700;
  color: #0f172a;
}
.text-green { color: #16a34a; }
.text-red { color: #dc2626; }
</style>