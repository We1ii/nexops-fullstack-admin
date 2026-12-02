<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-input
            v-model="query.keyword"
            placeholder="搜索域名 / 颁发机构 / 负责人"
            clearable
            style="width: 260px"
            @keyup.enter="loadList"
          />
          <el-button type="primary" plain @click="loadList">查询</el-button>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'cert:edit'" type="primary" icon="Plus" @click="openForm()">新增证书</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" stripe>
        <el-table-column prop="domain" label="域名" min-width="190" />
        <el-table-column prop="issuer" label="颁发机构" width="140" />
        <el-table-column prop="expireDate" label="到期日期" width="120" />
        <el-table-column label="剩余天数" width="130">
          <template #default="{ row }">
            <span v-if="row.daysLeft < 0" style="color: #dc2626; font-weight: 600">
              已过期 {{ Math.abs(row.daysLeft) }} 天
            </span>
            <span v-else-if="row.daysLeft <= 30" style="color: #d97706; font-weight: 600">
              仅剩 {{ row.daysLeft }} 天
            </span>
            <span v-else style="color: #16a34a">剩 {{ row.daysLeft }} 天</span>
          </template>
        </el-table-column>
        <el-table-column prop="healthStatus" label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.healthStatus)" size="small">
              {{ statusLabel(row.healthStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="renewCount" label="续期次数" width="90" />
        <el-table-column prop="ownerName" label="负责人" width="95" />
        <el-table-column prop="remark" label="部署备注" min-width="150" show-overflow-tooltip />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-popconfirm title="确认将该证书续期 365 天？" @confirm="handleRenew(row.id)">
              <template #reference>
                <el-button v-perm="'cert:edit'" link type="success">一键续期</el-button>
              </template>
            </el-popconfirm>
            <el-button v-perm="'cert:edit'" link type="primary" @click="openForm(row)">编辑</el-button>
            <el-popconfirm title="确认删除该证书监控？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button v-perm="'cert:edit'" link type="danger">删除</el-button>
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

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="editId ? '编辑证书信息' : '新增证书监控'" width="500px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="域名" required>
          <el-input v-model="form.domain" placeholder="如 api.nexops.io" />
        </el-form-item>
        <el-form-item label="颁发机构">
          <el-input v-model="form.issuer" placeholder="如 DigiCert / Let's Encrypt" />
        </el-form-item>
        <el-form-item label="到期日期" required>
          <el-date-picker
            v-model="form.expireDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择证书到期日"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="负责人">
          <el-input v-model="form.ownerName" placeholder="留空默认当前登录人" />
        </el-form-item>
        <el-form-item label="部署备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="如：生产 Nginx 主网关" />
        </el-form-item>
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
import { certApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ current: 1, size: 10, keyword: '' })

const dialogVisible = ref(false)
const editId = ref<number | null>(null)
const form = reactive({
  domain: '',
  issuer: "Let's Encrypt",
  expireDate: '',
  ownerName: '',
  remark: ''
})

const statusLabel = (s: string) => (s === 'EXPIRED' ? '已过期' : s === 'EXPIRING_SOON' ? '即将过期' : '正常')
const statusTag = (s: string) => (s === 'EXPIRED' ? 'danger' : s === 'EXPIRING_SOON' ? 'warning' : 'success')

async function loadList() {
  loading.value = true
  try {
    const res = await certApi.page(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function openForm(row?: any) {
  editId.value = row ? row.id : null
  Object.assign(form, {
    domain: row?.domain || '',
    issuer: row?.issuer || "Let's Encrypt",
    expireDate: row?.expireDate || '',
    ownerName: row?.ownerName || '',
    remark: row?.remark || ''
  })
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.domain.trim() || !form.expireDate) {
    ElMessage.warning('请填写域名和到期日期')
    return
  }
  saving.value = true
  try {
    if (editId.value) {
      await certApi.update(editId.value, form)
      ElMessage.success('证书已更新')
    } else {
      await certApi.create(form)
      ElMessage.success('证书已添加')
    }
    dialogVisible.value = false
    loadList()
  } finally {
    saving.value = false
  }
}

async function handleRenew(id: number) {
  await certApi.renew(id, 365)
  ElMessage.success('续期成功，有效期已顺延 365 天')
  loadList()
}

async function handleDelete(id: number) {
  await certApi.delete(id)
  ElMessage.success('已删除')
  loadList()
}

onMounted(loadList)
</script>