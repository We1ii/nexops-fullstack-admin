<template>
  <div class="page-container" v-loading="loading">
    <!-- KPI Row -->
    <div class="kpi-grid">
      <div class="kpi-card">
        <div class="kpi-label">纳管 IT 资产总数</div>
        <div class="kpi-value">{{ kpi.totalAssets ?? 0 }}</div>
        <div class="kpi-sub">总估值 ¥{{ formatMoney(kpi.totalAssetValue) }}</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">待处理工单</div>
        <div class="kpi-value text-blue">{{ kpi.openTickets ?? 0 }}</div>
        <div class="kpi-sub">紧急 {{ kpi.urgentTickets ?? 0 }} 单 · SLA 超时 <span style="color: #dc2626; font-weight: 600">{{ kpi.overdueTickets ?? 0 }}</span> 单</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">SLA 达标率 / 解决率</div>
        <div class="kpi-value text-green">{{ kpi.slaComplianceRate ?? 100 }}%</div>
        <div class="kpi-sub">工单解决率 {{ kpi.resolveRate ?? 0 }}%（共 {{ kpi.totalTickets ?? 0 }} 单）</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-label">服务满意度 / 活跃用户</div>
        <div class="kpi-value text-indigo">{{ kpi.avgRating ?? 5.0 }} ★</div>
        <div class="kpi-sub">平台用户 {{ kpi.totalUsers ?? 0 }} 人 · RBAC + 数据权限隔离</div>
      </div>
    </div>

    <!-- Charts Row -->
    <div class="charts-grid">
      <div class="card-panel">
        <div class="panel-header">近 7 日工单趋势</div>
        <div ref="trendChartRef" class="chart-box"></div>
      </div>
      <div class="card-panel">
        <div class="panel-header">工单状态分布</div>
        <div ref="statusChartRef" class="chart-box"></div>
      </div>
    </div>

    <div class="bottom-grid">
      <div class="card-panel">
        <div class="panel-header">IT 资产分类统计</div>
        <div ref="assetChartRef" class="chart-box-sm"></div>
      </div>

      <div class="card-panel">
        <div class="panel-header-flex">
          <span>最新工单动态</span>
          <el-button link type="primary" @click="router.push('/tickets')">查看全部</el-button>
        </div>
        <el-table :data="recentTickets" size="small" stripe>
          <el-table-column prop="ticketNo" label="工单号" width="145" />
          <el-table-column prop="title" label="标题" show-overflow-tooltip />
          <el-table-column prop="priority" label="优先级" width="85">
            <template #default="{ row }">
              <el-tag :type="priorityTag(row.priority)" size="small">{{ row.priority }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="105">
            <template #default="{ row }">
              <el-tag :type="statusTag(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="assigneeName" label="处理人" width="90">
            <template #default="{ row }">{{ row.assigneeName || '待派单' }}</template>
          </el-table-column>
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { dashboardApi } from '@/api'

const router = useRouter()
const loading = ref(false)
const kpi = ref<Record<string, any>>({})
const recentTickets = ref<any[]>([])

const trendChartRef = ref<HTMLElement>()
const statusChartRef = ref<HTMLElement>()
const assetChartRef = ref<HTMLElement>()
let charts: echarts.ECharts[] = []

const statusMap: Record<string, string> = {
  OPEN: '待接单',
  IN_PROGRESS: '处理中',
  RESOLVED: '待验收',
  CLOSED: '已关闭',
  REJECTED: '已驳回'
}

const categoryMap: Record<string, string> = {
  SERVER: '服务器',
  LAPTOP: '笔记本',
  NETWORK: '网络设备',
  MONITOR: '显示器',
  LICENSE: '软件许可'
}

function statusLabel(s: string) {
  return statusMap[s] || s
}

function statusTag(s: string) {
  if (s === 'OPEN') return 'warning'
  if (s === 'IN_PROGRESS') return 'primary'
  if (s === 'RESOLVED') return 'success'
  if (s === 'REJECTED') return 'danger'
  return 'info'
}

function priorityTag(p: string) {
  if (p === 'URGENT') return 'danger'
  if (p === 'HIGH') return 'warning'
  if (p === 'MEDIUM') return 'primary'
  return 'info'
}

function formatMoney(v: any) {
  const n = Number(v || 0)
  return n.toLocaleString('zh-CN', { minimumFractionDigits: 0, maximumFractionDigits: 2 })
}

async function loadData() {
  loading.value = true
  try {
    const data = await dashboardApi.overview()
    kpi.value = data.kpi || {}
    recentTickets.value = data.recentTickets || []
    await nextTick()
    renderCharts(data)
  } finally {
    loading.value = false
  }
}

function renderCharts(data: any) {
  charts.forEach((c) => c.dispose())
  charts = []

  if (trendChartRef.value) {
    const c = echarts.init(trendChartRef.value)
    c.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 36, right: 20, top: 20, bottom: 28 },
      xAxis: { type: 'category', data: data.trendDates || [] },
      yAxis: { type: 'value', minInterval: 1 },
      series: [
        {
          name: '新增工单',
          type: 'line',
          smooth: true,
          data: data.trendCounts || [],
          lineStyle: { width: 3, color: '#3b82f6' },
          areaStyle: {
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: 'rgba(59,130,246,0.32)' },
              { offset: 1, color: 'rgba(59,130,246,0.02)' }
            ])
          }
        }
      ]
    })
    charts.push(c)
  }

  if (statusChartRef.value) {
    const c = echarts.init(statusChartRef.value)
    const statusObj = data.ticketByStatus || {}
    const pieData = Object.keys(statusObj).map((k) => ({
      name: statusMap[k] || k,
      value: statusObj[k]
    }))
    c.setOption({
      tooltip: { trigger: 'item' },
      legend: { bottom: 0 },
      series: [
        {
          type: 'pie',
          radius: ['45%', '70%'],
          center: ['50%', '44%'],
          itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
          data: pieData
        }
      ]
    })
    charts.push(c)
  }

  if (assetChartRef.value) {
    const c = echarts.init(assetChartRef.value)
    const catObj = data.assetByCategory || {}
    const labels = Object.keys(catObj).map((k) => categoryMap[k] || k)
    const values = Object.values(catObj)
    c.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 36, right: 16, top: 18, bottom: 28 },
      xAxis: { type: 'category', data: labels },
      yAxis: { type: 'value', minInterval: 1 },
      series: [
        {
          type: 'bar',
          barWidth: 32,
          itemStyle: { color: '#6366f1', borderRadius: [6, 6, 0, 0] },
          data: values
        }
      ]
    })
    charts.push(c)
  }
}

function handleResize() {
  charts.forEach((c) => c.resize())
}

onMounted(() => {
  loadData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  charts.forEach((c) => c.dispose())
})
</script>

<style scoped>
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}
.kpi-card {
  background: #ffffff;
  border-radius: 12px;
  padding: 20px;
  border: 1px solid #eef2f7;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.04);
}
.kpi-label {
  font-size: 13px;
  color: #64748b;
  margin-bottom: 10px;
}
.kpi-value {
  font-size: 28px;
  font-weight: 700;
  color: #0f172a;
}
.kpi-sub {
  margin-top: 8px;
  font-size: 12px;
  color: #94a3b8;
}
.text-blue { color: #2563eb; }
.text-green { color: #16a34a; }
.text-indigo { color: #4f46e5; }
.charts-grid {
  display: grid;
  grid-template-columns: 1.5fr 1fr;
  gap: 16px;
}
.bottom-grid {
  display: grid;
  grid-template-columns: 1fr 1.4fr;
  gap: 16px;
}
.panel-header {
  font-size: 15px;
  font-weight: 600;
  color: #0f172a;
  margin-bottom: 12px;
}
.panel-header-flex {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 15px;
  font-weight: 600;
  color: #0f172a;
  margin-bottom: 12px;
}
.chart-box {
  height: 260px;
}
.chart-box-sm {
  height: 250px;
}
@media (max-width: 1100px) {
  .kpi-grid { grid-template-columns: repeat(2, 1fr); }
  .charts-grid, .bottom-grid { grid-template-columns: 1fr; }
}
</style>
