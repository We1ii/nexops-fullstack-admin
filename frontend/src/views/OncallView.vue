<template>
  <div class="page-container">
    <!-- 顶部今日值班高亮横幅 -->
    <el-alert
      v-if="todayDuty"
      type="success"
      show-icon
      :closable="false"
      :title="`今日值班（${todayDuty.dutyDate} · ${shiftLabel(todayDuty.shiftType)}）— 主值班：${todayDuty.primaryUserName}（电话：${todayDuty.primaryPhone || '未填写'}）${todayDuty.backupUserName ? ' ｜ 备值班：' + todayDuty.backupUserName : ''}`"
    />
    <el-alert
      v-else
      type="warning"
      show-icon
      :closable="false"
      title="今日暂未安排值班工程师，请运维主管及时排班！"
    />

    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 260px"
            @change="loadList"
          />
          <el-input
            v-model="query.keyword"
            placeholder="搜索主/备值班人姓名"
            clearable
            style="width: 200px"
            @keyup.enter="loadList"
          />
          <el-button type="primary" plain @click="loadList">查询</el-button>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'oncall:edit'" type="primary" icon="Plus" @click="openForm()">新增排班</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" stripe>
        <el-table-column prop="dutyDate" label="值班日期" width="130" />
        <el-table-column prop="shiftType" label="班次" width="100">
          <template #default="{ row }">
            <el-tag :type="row.shiftType === 'NIGHT' ? 'warning' : 'primary'" size="small">
              {{ shiftLabel(row.shiftType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="primaryUserName" label="主值班人" width="120" />
        <el-table-column prop="primaryPhone" label="联系电话" width="145">
          <template #default="{ row }">{{ row.primaryPhone || '-' }}</template>
        </el-table-column>
        <el-table-column prop="backupUserName" label="备值班人" width="120">
          <template #default="{ row }">{{ row.backupUserName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="值班备注" min-width="200" show-overflow-tooltip />
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button v-perm="'oncall:edit'" link type="primary" @click="openForm(row)">编辑</el-button>
            <el-popconfirm title="确认删除该排班记录？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button v-perm="'oncall:edit'" link type="danger">删除</el-button>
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

    <!-- 新增/编辑排班弹窗 -->
    <el-dialog v-model="dialogVisible" :title="editId ? '编辑排班' : '新增排班'" width="500px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="值班日期" required>
          <el-date-picker
            v-model="form.dutyDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择值班日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="班次">
          <el-radio-group v-model="form.shiftType">
            <el-radio-button value="ALL_DAY">全天</el-radio-button>
            <el-radio-button value="DAY">白班</el-radio-button>
            <el-radio-button value="NIGHT">夜班</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="主值班人" required>
          <el-select v-model="form.primaryUserId" filterable placeholder="选择主值班工程师" style="width: 100%">
            <el-option v-for="u in userOptions" :key="u.id" :label="`${u.nickname} (${u.department || ''})`" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="备值班人">
          <el-select v-model="form.backupUserId" clearable filterable placeholder="可选备值班工程师" style="width: 100%">
            <el-option v-for="u in userOptions" :key="u.id" :label="`${u.nickname} (${u.department || ''})`" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="值班备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="如：重点关注夜间定时任务与核心集群告警" />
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
import { oncallApi, userApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const todayDuty = ref<any>(null)
const rows = ref<any[]>([])
const total = ref(0)
const userOptions = ref<any[]>([])
const dateRange = ref<string[]>([])

const query = reactive({ current: 1, size: 10, keyword: '' })

const dialogVisible = ref(false)
const editId = ref<number | null>(null)
const form = reactive({
  dutyDate: '',
  shiftType: 'ALL_DAY',
  primaryUserId: undefined as number | undefined,
  backupUserId: undefined as number | undefined,
  remark: ''
})

const shiftLabel = (s: string) => (s === 'DAY' ? '白班' : s === 'NIGHT' ? '夜班' : '全天')

async function loadToday() {
  todayDuty.value = await oncallApi.today()
}

async function loadList() {
  loading.value = true
  try {
    const params: Record<string, any> = { ...query }
    if (dateRange.value && dateRange.value.length === 2) {
      params.startDate = dateRange.value[0]
      params.endDate = dateRange.value[1]
    }
    const res = await oncallApi.page(params)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function openForm(row?: any) {
  editId.value = row ? row.id : null
  Object.assign(form, {
    dutyDate: row?.dutyDate || '',
    shiftType: row?.shiftType || 'ALL_DAY',
    primaryUserId: row?.primaryUserId || undefined,
    backupUserId: row?.backupUserId || undefined,
    remark: row?.remark || ''
  })
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.dutyDate || !form.primaryUserId) {
    ElMessage.warning('请选择值班日期和主值班人')
    return
  }
  saving.value = true
  try {
    if (editId.value) {
      await oncallApi.update(editId.value, form)
      ElMessage.success('排班已更新')
    } else {
      await oncallApi.create(form)
      ElMessage.success('排班已新增')
    }
    dialogVisible.value = false
    loadList()
    loadToday()
  } finally {
    saving.value = false
  }
}

async function handleDelete(id: number) {
  await oncallApi.delete(id)
  ElMessage.success('已删除')
  loadList()
  loadToday()
}

onMounted(async () => {
  loadToday()
  loadList()
  userOptions.value = await userApi.options()
})
</script>