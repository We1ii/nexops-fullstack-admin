<template>
  <div class="monitor-page">
    <!-- 顶部控制栏 -->
    <div class="header-bar">
      <div class="header-left">
        <span class="title">系统运行监控中心</span>
        <el-tag type="info" size="small" effect="plain">采集时间：{{ metrics.timestamp || '-' }}</el-tag>
      </div>
      <div class="header-right">
        <el-switch
          v-model="autoRefresh"
          active-text="5秒自动刷新"
          inactive-text="手动刷新"
          @change="toggleAutoRefresh"
        />
        <el-button type="primary" :loading="loading" @click="loadMetrics">立即刷新</el-button>
      </div>
    </div>

    <!-- 第 1 排：4 张基础设施状态卡片 -->
    <el-row :gutter="16" class="row-gap">
      <el-col :span="6">
        <el-card shadow="never" class="kpi-card">
          <div class="kpi-label">JVM 堆内存使用</div>
          <div class="kpi-val primary">
            {{ metrics.jvm?.heapUsedMb ?? 0 }} <span class="unit">/ {{ metrics.jvm?.heapMaxMb ?? 0 }} MB</span>
          </div>
          <div class="kpi-sub">占用率 {{ metrics.jvm?.heapUsagePercent ?? 0 }}% · 非堆 {{ metrics.jvm?.nonHeapUsedMb ?? 0 }} MB</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="kpi-card">
          <div class="kpi-label">JVM 活跃线程数</div>
          <div class="kpi-val">
            {{ metrics.jvm?.liveThreads ?? 0 }} <span class="unit">峰值 {{ metrics.jvm?.peakThreads ?? 0 }}</span>
          </div>
          <div class="kpi-sub">守护线程 {{ metrics.jvm?.daemonThreads ?? 0 }} · CPU {{ metrics.jvm?.cpuCores ?? 0 }} 核</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="kpi-card">
          <div class="kpi-label">缓存与分布式锁引擎</div>
          <div class="kpi-val">
            <el-tag :type="metrics.infra?.redisActive ? 'success' : 'warning'" size="large">
              {{ metrics.infra?.redisActive ? 'Redis 在线' : '本地并发降级' }}
            </el-tag>
          </div>
          <div class="kpi-sub">{{ metrics.infra?.cacheMode || '-' }}</div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="kpi-card">
          <div class="kpi-label">WebSocket 实时推送</div>
          <div class="kpi-val success">
            {{ metrics.infra?.wsOnlineSessions ?? 0 }} <span class="unit">连接</span>
          </div>
          <div class="kpi-sub">在线用户 {{ metrics.infra?.wsOnlineUsers ?? 0 }} 人 · 运行 {{ formatUptime(metrics.jvm?.uptimeSeconds) }}</div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 第 2 排：JVM 内存仪表盘 + HikariCP 数据库连接池与运行环境 -->
    <el-row :gutter="16" class="row-gap">
      <el-col :span="9">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>JVM 堆内存水位</span>
              <el-tag size="small" :type="heapTagType">{{ metrics.jvm?.heapUsagePercent ?? 0 }}%</el-tag>
            </div>
          </template>
          <div ref="gaugeRef" class="gauge-box"></div>
        </el-card>
      </el-col>

      <el-col :span="15">
        <el-card shadow="never" style="height: 100%">
          <template #header>
            <div class="card-header">
              <span>HikariCP 数据库连接池 &amp; 运行环境</span>
              <el-tag type="success" size="small">{{ metrics.datasource?.poolName || 'HikariPool' }}</el-tag>
            </div>
          </template>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="活跃连接数">
              <strong style="color: #2563eb">{{ metrics.datasource?.activeConnections ?? 0 }}</strong>
            </el-descriptions-item>
            <el-descriptions-item label="空闲 / 总连接">
              {{ metrics.datasource?.idleConnections ?? 0 }} / {{ metrics.datasource?.totalConnections ?? 0 }}（上限 {{ metrics.datasource?.maximumPoolSize ?? 0 }}）
            </el-descriptions-item>
            <el-descriptions-item label="等待连接线程">
              <span :style="{ color: (metrics.datasource?.threadsAwaitingConnection ?? 0) > 0 ? '#ef4444' : '#10b981', fontWeight: 600 }">
                {{ metrics.datasource?.threadsAwaitingConnection ?? 0 }}
              </span>
            </el-descriptions-item>
            <el-descriptions-item label="数据源地址">{{ metrics.datasource?.jdbcUrl || '-' }}</el-descriptions-item>
            <el-descriptions-item label="JDK 版本">{{ metrics.jvm?.javaVersion || '-' }}</el-descriptions-item>
            <el-descriptions-item label="操作系统">{{ metrics.jvm?.osName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="JVM 启动时间">{{ metrics.jvm?.startTime || '-' }}</el-descriptions-item>
            <el-descriptions-item label="GC 累计统计">
              {{ metrics.gc?.totalCount ?? 0 }} 次 / {{ metrics.gc?.totalTimeMs ?? 0 }} ms
            </el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>
    </el-row>

    <!-- 第 3 排：自定义隔离线程池实时监控 -->
    <el-row :gutter="16" class="row-gap">
      <el-col :span="12" v-for="pool in metrics.threadPools || []" :key="pool.name">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <div>
                <strong>{{ pool.name }}</strong>
                <span class="pool-desc">（{{ pool.description }}）</span>
              </div>
              <el-tag size="small" type="primary">{{ pool.threadPrefix }}*</el-tag>
            </div>
          </template>

          <div class="pool-grid">
            <div class="pool-item">
              <span class="p-label">核心 / 最大线程</span>
              <span class="p-val">{{ pool.corePoolSize }} / {{ pool.maxPoolSize }}</span>
            </div>
            <div class="pool-item">
              <span class="p-label">当前池大小 / 历史峰值</span>
              <span class="p-val">{{ pool.poolSize }} / {{ pool.largestPoolSize }}</span>
            </div>
            <div class="pool-item">
              <span class="p-label">当前活跃线程</span>
              <span class="p-val active">{{ pool.activeCount }}</span>
            </div>
            <div class="pool-item">
              <span class="p-label">累计完成任务</span>
              <span class="p-val done">{{ pool.completedTaskCount }}</span>
            </div>
          </div>

          <div class="progress-block">
            <div class="prog-title">
              <span>线程活跃占比</span>
              <span>{{ pool.activeCount }} / {{ pool.maxPoolSize }} ({{ pool.activeRatio }}%)</span>
            </div>
            <el-progress :percentage="Math.min(100, pool.activeRatio || 0)" :stroke-width="10" />
          </div>

          <div class="progress-block">
            <div class="prog-title">
              <span>有界队列堆积</span>
              <span>{{ pool.queueSize }} / {{ pool.queueCapacity }}</span>
            </div>
            <el-progress
              :percentage="pool.queueCapacity ? Math.min(100, Math.round((pool.queueSize * 100) / pool.queueCapacity)) : 0"
              :stroke-width="10"
              status="success"
            />
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 第 4 排：GC 收集器明细 -->
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>JVM 垃圾回收器（GC）明细</span>
          <span class="pool-desc">通过 ManagementFactory MXBean 实时采集</span>
        </div>
      </template>
      <el-table :data="metrics.gc?.collectors || []" size="small" stripe>
        <el-table-column prop="name" label="收集器名称" />
        <el-table-column prop="count" label="累计回收次数" width="160" />
        <el-table-column prop="timeMs" label="累计 STW 耗时 (ms)" width="180" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { monitorApi } from '@/api'

const loading = ref(false)
const autoRefresh = ref(false)
const metrics = ref<any>({})
const gaugeRef = ref<HTMLElement | null>(null)
let gaugeChart: echarts.ECharts | null = null
let timer: number | null = null

const heapTagType = computed(() => {
  const pct = metrics.value?.jvm?.heapUsagePercent ?? 0
  if (pct >= 85) return 'danger'
  if (pct >= 70) return 'warning'
  return 'success'
})

const formatUptime = (sec?: number) => {
  if (!sec || sec <= 0) return '0m'
  const h = Math.floor(sec / 3600)
  const m = Math.floor((sec % 3600) / 60)
  const s = sec % 60
  if (h > 0) return `${h}h ${m}m`
  if (m > 0) return `${m}m ${s}s`
  return `${s}s`
}

const renderGauge = () => {
  if (!gaugeRef.value) return
  if (!gaugeChart) {
    gaugeChart = echarts.init(gaugeRef.value)
  }
  const pct = metrics.value?.jvm?.heapUsagePercent ?? 0
  gaugeChart.setOption({
    series: [
      {
        type: 'gauge',
        startAngle: 200,
        endAngle: -20,
        min: 0,
        max: 100,
        progress: { show: true, width: 14 },
        axisLine: { lineStyle: { width: 14 } },
        axisTick: { show: false },
        splitLine: { length: 8, lineStyle: { width: 2, color: '#999' } },
        axisLabel: { distance: 18, fontSize: 11 },
        pointer: { show: true, length: '55%' },
        detail: {
          valueAnimation: true,
          fontSize: 22,
          fontWeight: 700,
          offsetCenter: [0, '68%'],
          formatter: '{value}%'
        },
        data: [{ value: pct, name: 'Heap Used' }]
      }
    ]
  })
}

const loadMetrics = async () => {
  loading.value = true
  try {
    metrics.value = await monitorApi.metrics()
    await nextTick()
    renderGauge()
  } finally {
    loading.value = false
  }
}

const toggleAutoRefresh = (val: boolean | string | number) => {
  if (timer) {
    window.clearInterval(timer)
    timer = null
  }
  if (val) {
    timer = window.setInterval(loadMetrics, 5000)
  }
}

const handleResize = () => {
  gaugeChart?.resize()
}

onMounted(() => {
  loadMetrics()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
  window.removeEventListener('resize', handleResize)
  gaugeChart?.dispose()
})
</script>

<style scoped>
.header-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}
.header-left,
.header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}
.title {
  font-size: 18px;
  font-weight: 700;
  color: #111827;
}
.row-gap {
  margin-bottom: 16px;
}
.kpi-card {
  min-height: 112px;
}
.kpi-label {
  font-size: 13px;
  color: #6b7280;
  margin-bottom: 8px;
}
.kpi-val {
  font-size: 24px;
  font-weight: 700;
  color: #111827;
  margin-bottom: 6px;
}
.kpi-val.primary {
  color: #2563eb;
}
.kpi-val.success {
  color: #10b981;
}
.kpi-val .unit {
  font-size: 13px;
  font-weight: 400;
  color: #6b7280;
}
.kpi-sub {
  font-size: 12px;
  color: #9ca3af;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.pool-desc {
  font-size: 12px;
  color: #6b7280;
  font-weight: 400;
}
.gauge-box {
  height: 220px;
  width: 100%;
}
.pool-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  margin-bottom: 14px;
}
.pool-item {
  background: #f9fafb;
  border-radius: 6px;
  padding: 8px 10px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.p-label {
  font-size: 12px;
  color: #6b7280;
}
.p-val {
  font-size: 16px;
  font-weight: 700;
  color: #111827;
}
.p-val.active {
  color: #2563eb;
}
.p-val.done {
  color: #10b981;
}
.progress-block {
  margin-top: 10px;
}
.prog-title {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: #4b5563;
  margin-bottom: 4px;
}
</style>
