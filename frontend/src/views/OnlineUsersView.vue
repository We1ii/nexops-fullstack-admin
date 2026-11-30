<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <span style="font-weight: 600; font-size: 15px">在线用户与会话监控</span>
          <el-tag :type="storageMode === 'Redis' ? 'success' : 'warning'" size="small">
            会话存储引擎：{{ storageMode === 'Redis' ? 'Redis 缓存' : '本地内存降级模式' }}
          </el-tag>
        </div>
        <div class="toolbar-right">
          <el-button icon="Refresh" @click="loadData">刷新列表</el-button>
        </div>
      </div>

      <el-table :data="sessions" v-loading="loading" stripe>
        <el-table-column prop="jti" label="会话 ID (JTI)" min-width="180" show-overflow-tooltip />
        <el-table-column prop="username" label="用户名" width="120" />
        <el-table-column prop="nickname" label="姓名" width="120" />
        <el-table-column prop="department" label="所属部门" width="140" />
        <el-table-column prop="ipAddress" label="登录 IP" width="140" />
        <el-table-column prop="loginTime" label="登录时间" width="175" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-popconfirm title="确认强制踢出该会话？对方下次请求将立即失效" @confirm="kick(row.jti)">
              <template #reference>
                <el-button v-perm="'sys:user:edit'" link type="danger">强退下线</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { onlineApi } from '@/api'

const loading = ref(false)
const storageMode = ref('Redis')
const sessions = ref<any[]>([])

async function loadData() {
  loading.value = true
  try {
    const res = await onlineApi.list()
    storageMode.value = res.storageMode
    sessions.value = res.sessions || []
  } finally {
    loading.value = false
  }
}

async function kick(jti: string) {
  await onlineApi.forceLogout(jti)
  ElMessage.success('已将该会话踢出下线')
  loadData()
}

onMounted(loadData)
</script>
