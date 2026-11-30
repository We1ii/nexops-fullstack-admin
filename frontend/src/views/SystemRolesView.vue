<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <span style="font-weight: 600; font-size: 15px">角色与 RBAC 菜单权限矩阵</span>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'sys:role:edit'" type="primary" icon="Plus" @click="openForm()">新增角色</el-button>
        </div>
      </div>

      <el-table :data="roles" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="roleCode" label="角色编码" width="150" />
        <el-table-column prop="roleName" label="角色名称" width="150" />
        <el-table-column prop="dataScope" label="数据权限" width="130">
          <template #default="{ row }">
            <el-tag :type="scopeTag(row.dataScope)" size="small">{{ scopeLabel(row.dataScope) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="职责说明" min-width="220" />
        <el-table-column label="已授权节点数" width="130">
          <template #default="{ row }">
            <el-tag type="primary" size="small">{{ row.menuIds?.length || 0 }} 项权限</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button v-perm="'sys:role:edit'" link type="primary" @click="openForm(row)">配置权限</el-button>
            <el-popconfirm v-if="row.id !== 1" title="确认删除该角色？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button v-perm="'sys:role:edit'" link type="danger">删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="editId ? '编辑角色与权限' : '新增角色'" width="540px">
      <el-form :model="form" label-width="85px">
        <el-form-item label="角色编码" required>
          <el-input v-model="form.roleCode" :disabled="!!editId" placeholder="如 AUDITOR" />
        </el-form-item>
        <el-form-item label="角色名称" required>
          <el-input v-model="form.roleName" placeholder="如 安全审计员" />
        </el-form-item>
        <el-form-item label="职责说明">
          <el-input v-model="form.description" />
        </el-form-item>
        <el-form-item label="数据权限">
          <el-select v-model="form.dataScope" style="width: 100%">
            <el-option label="全部数据 (ALL)" value="ALL" />
            <el-option label="本部门数据 (DEPT)" value="DEPT" />
            <el-option label="仅本人数据 (SELF)" value="SELF" />
          </el-select>
        </el-form-item>
        <el-form-item label="菜单/按钮权限">
          <el-tree
            ref="treeRef"
            :data="menuTree"
            node-key="id"
            show-checkbox
            default-expand-all
            check-strictly
            :props="{ label: 'menuName', children: 'children' }"
            class="perm-tree"
          >
            <template #default="{ data }">
              <span>{{ data.menuName }}</span>
              <el-tag size="small" type="info" style="margin-left: 8px">{{ data.permCode || data.menuType }}</el-tag>
            </template>
          </el-tree>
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
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, type ElTree } from 'element-plus'
import { roleApi, type MenuItem } from '@/api'

const loading = ref(false)
const saving = ref(false)
const roles = ref<any[]>([])
const menuTree = ref<MenuItem[]>([])
const treeRef = ref<InstanceType<typeof ElTree>>()

const dialogVisible = ref(false)
const editId = ref<number | null>(null)
const form = reactive({
  roleCode: '',
  roleName: '',
  description: '',
  dataScope: 'ALL',
  status: 1
})

const scopeLabel = (s?: string) => (s === 'SELF' ? '仅本人数据' : s === 'DEPT' ? '本部门数据' : '全部数据')
const scopeTag = (s?: string) => (s === 'SELF' ? 'warning' : s === 'DEPT' ? 'primary' : 'success')

async function loadData() {
  loading.value = true
  try {
    const [rList, tree] = await Promise.all([roleApi.list(), roleApi.menuTree()])
    roles.value = rList
    menuTree.value = tree
  } finally {
    loading.value = false
  }
}

async function openForm(row?: any) {
  editId.value = row ? row.id : null
  Object.assign(form, {
    roleCode: row?.roleCode || '',
    roleName: row?.roleName || '',
    description: row?.description || '',
    dataScope: row?.dataScope || 'ALL',
    status: row?.status ?? 1
  })
  dialogVisible.value = true
  await nextTick()
  treeRef.value?.setCheckedKeys(row?.menuIds || [], false)
}

async function handleSave() {
  if (!form.roleCode || !form.roleName) {
    ElMessage.warning('请填写角色编码和名称')
    return
  }
  const checkedKeys = (treeRef.value?.getCheckedKeys(false) || []) as number[]
  saving.value = true
  try {
    const payload = { ...form, menuIds: checkedKeys }
    if (editId.value) {
      await roleApi.update(editId.value, payload)
      ElMessage.success('角色权限已更新')
    } else {
      await roleApi.create(payload)
      ElMessage.success('角色已创建')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

async function handleDelete(id: number) {
  await roleApi.delete(id)
  ElMessage.success('已删除')
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.perm-tree {
  width: 100%;
  max-height: 280px;
  overflow-y: auto;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  padding: 8px;
}
</style>
