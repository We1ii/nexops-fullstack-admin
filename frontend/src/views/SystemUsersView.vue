<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-input v-model="query.keyword" placeholder="搜索用户名 / 姓名 / 部门" clearable style="width: 240px" @keyup.enter="loadList" />
          <el-button type="primary" plain @click="loadList">查询</el-button>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'sys:user:edit'" type="primary" icon="Plus" @click="openForm()">新增用户</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="username" label="用户名" width="120" />
        <el-table-column prop="nickname" label="姓名" width="110" />
        <el-table-column prop="department" label="部门" width="130" />
        <el-table-column prop="email" label="邮箱" min-width="170" />
        <el-table-column label="角色" min-width="160">
          <template #default="{ row }">
            <el-tag v-for="r in row.roles" :key="r.id" size="small" style="margin-right: 6px">
              {{ r.roleName }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button v-perm="'sys:user:edit'" link type="primary" @click="openForm(row)">编辑</el-button>
            <el-popconfirm v-if="row.id !== 1" title="确认删除该用户？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button v-perm="'sys:user:edit'" link type="danger">删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="editId ? '编辑用户' : '新增用户'" width="500px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="用户名" required>
          <el-input v-model="form.username" :disabled="!!editId" />
        </el-form-item>
        <el-form-item :label="editId ? '重置密码' : '初始密码'">
          <el-input v-model="form.password" type="password" show-password :placeholder="editId ? '留空则不修改' : '默认 123456'" />
        </el-form-item>
        <el-form-item label="姓名" required>
          <el-input v-model="form.nickname" />
        </el-form-item>
        <el-form-item label="部门">
          <el-input v-model="form.department" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="分配角色">
          <el-select v-model="form.roleIds" multiple style="width: 100%">
            <el-option v-for="r in roleList" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="账号状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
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
import { roleApi, userApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const roleList = ref<any[]>([])

const query = reactive({ current: 1, size: 10, keyword: '' })
const dialogVisible = ref(false)
const editId = ref<number | null>(null)

const form = reactive({
  username: '',
  password: '',
  nickname: '',
  department: '',
  email: '',
  phone: '',
  status: 1,
  roleIds: [] as number[]
})

async function loadList() {
  loading.value = true
  try {
    const res = await userApi.page(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function openForm(row?: any) {
  editId.value = row ? row.id : null
  Object.assign(form, {
    username: row?.username || '',
    password: '',
    nickname: row?.nickname || '',
    department: row?.department || '',
    email: row?.email || '',
    phone: row?.phone || '',
    status: row?.status ?? 1,
    roleIds: row?.roleIds ? [...row.roleIds] : []
  })
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.username || !form.nickname) {
    ElMessage.warning('请填写用户名和姓名')
    return
  }
  saving.value = true
  try {
    if (editId.value) {
      await userApi.update(editId.value, form)
      ElMessage.success('用户已更新')
    } else {
      await userApi.create(form)
      ElMessage.success('用户已新增')
    }
    dialogVisible.value = false
    loadList()
  } finally {
    saving.value = false
  }
}

async function handleDelete(id: number) {
  await userApi.delete(id)
  ElMessage.success('已删除')
  loadList()
}

onMounted(async () => {
  loadList()
  roleList.value = await roleApi.list()
})
</script>
