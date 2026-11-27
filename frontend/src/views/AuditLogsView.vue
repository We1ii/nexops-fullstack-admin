<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-input v-model="query.username" placeholder="操作人用户名" clearable style="width: 160px" @keyup.enter="loadList" />
          <el-input v-model="query.module" placeholder="业务模块" clearable style="width: 160px" @keyup.enter="loadList" />
          <el-select v-model="query.status" placeholder="执行结果" clearable style="width: 120px" @change="loadList">
            <el-option label="成功" :value="1" />
            <el-option label="失败" :value="0" />
          </el-select>
          <el-button type="primary" plain @click="loadList">查询</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" stripe size="small">
        <el-table-column prop="createTime" label="操作时间" width="165" />
        <el-table-column prop="username" label="操作人" width="100" />
        <el-table-column prop="module" label="模块" width="100" />
        <el-table-column prop="action" label="动作" width="120" />
        <el-table-column prop="method" label="HTTP" width="80">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.method }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="requestUri" label="接口路径" min-width="180" show-overflow-tooltip />
        <el-table-column prop="requestParams" label="请求参数（脱敏）" min-width="200" show-overflow-tooltip />
        <el-table-column prop="ipAddress" label="来源 IP" width="125" />
        <el-table-column prop="costMs" label="耗时" width="85">
          <template #default="{ row }">{{ row.costMs }} ms</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ row.status === 1 ? '成功' : '失败' }}
            </el-tag>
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
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { auditApi } from '@/api'

const loading = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ current: 1, size: 15, username: '', module: '', status: undefined as number | undefined })

async function loadList() {
  loading.value = true
  try {
    const res = await auditApi.page(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

onMounted(loadList)
</script>
