<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-input v-model="keyword" placeholder="搜索部门名称" clearable style="width: 220px" @keyup.enter="loadTree" />
          <el-button type="primary" plain @click="loadTree">查询</el-button>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'sys:dept:edit'" type="primary" icon="Plus" @click="openForm()">新增部门</el-button>
        </div>
      </div>

      <el-table
        :data="treeData"
        v-loading="loading"
        row-key="id"
        default-expand-all
        :tree-props="{ children: 'children' }"
        stripe
      >
        <el-table-column prop="deptName" label="部门名称" min-width="220" />
        <el-table-column prop="leader" label="负责人" width="120" />
        <el-table-column prop="phone" label="联系电话" width="150" />
        <el-table-column prop="sortOrder" label="排序" width="80" />
        <el-table-column prop="status" label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ row.status === 1 ? '正常' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button v-perm="'sys:dept:edit'" link type="primary" @click="openForm(undefined, row.id)">新增下级</el-button>
            <el-button v-perm="'sys:dept:edit'" link type="primary" @click="openForm(row)">编辑</el-button>
            <el-popconfirm title="确认删除该部门？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button v-perm="'sys:dept:edit'" link type="danger">删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="editId ? '编辑部门' : '新增部门'" width="480px">
      <el-form :model="form" label-width="85px">
        <el-form-item label="上级部门">
          <el-tree-select
            v-model="form.parentId"
            :data="parentOptions"
            :props="{ label: 'deptName', value: 'id', children: 'children' }"
            check-strictly
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="部门名称" required>
          <el-input v-model="form.deptName" placeholder="如 云原生架构组" />
        </el-form-item>
        <el-form-item label="负责人">
          <el-input v-model="form.leader" />
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="form.sortOrder" :min="0" />
        </el-form-item>
        <el-form-item label="状态">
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
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { deptApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const treeData = ref<any[]>([])

const dialogVisible = ref(false)
const editId = ref<number | null>(null)
const form = reactive({
  parentId: 0,
  deptName: '',
  leader: '',
  phone: '',
  sortOrder: 0,
  status: 1
})

const parentOptions = computed(() => [
  { id: 0, deptName: '顶级部门（无上级）', children: treeData.value }
])

async function loadTree() {
  loading.value = true
  try {
    treeData.value = await deptApi.tree(keyword.value || undefined)
  } finally {
    loading.value = false
  }
}

function openForm(row?: any, presetParentId?: number) {
  editId.value = row ? row.id : null
  Object.assign(form, {
    parentId: row ? row.parentId : (presetParentId ?? 0),
    deptName: row?.deptName || '',
    leader: row?.leader || '',
    phone: row?.phone || '',
    sortOrder: row?.sortOrder ?? 0,
    status: row?.status ?? 1
  })
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.deptName.trim()) {
    ElMessage.warning('请填写部门名称')
    return
  }
  saving.value = true
  try {
    if (editId.value) {
      await deptApi.update(editId.value, form)
      ElMessage.success('部门已更新')
    } else {
      await deptApi.create(form)
      ElMessage.success('部门已新增')
    }
    dialogVisible.value = false
    loadTree()
  } finally {
    saving.value = false
  }
}

async function handleDelete(id: number) {
  await deptApi.delete(id)
  ElMessage.success('已删除')
  loadTree()
}

onMounted(loadTree)
</script>
