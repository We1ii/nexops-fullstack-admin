<template>
  <div class="dict-grid">
    <!-- Left: Dict Types -->
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <span style="font-weight: 600">字典类型</span>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'sys:dict:edit'" type="primary" size="small" icon="Plus" @click="openTypeForm()">新增</el-button>
        </div>
      </div>

      <el-table
        :data="types"
        v-loading="loadingTypes"
        highlight-current-row
        size="small"
        @current-change="selectType"
      >
        <el-table-column prop="dictName" label="名称" min-width="110" />
        <el-table-column prop="dictType" label="编码" min-width="120" />
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button v-perm="'sys:dict:edit'" link type="primary" size="small" @click.stop="openTypeForm(row)">改</el-button>
            <el-popconfirm title="将同步删除下属字典项，确认？" @confirm="deleteType(row.id)">
              <template #reference>
                <el-button v-perm="'sys:dict:edit'" link type="danger" size="small" @click.stop>删</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- Right: Dict Items -->
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <span style="font-weight: 600">
            字典项列表
            <el-tag v-if="activeType" type="primary" size="small" style="margin-left: 8px">
              {{ activeType.dictName }} ({{ activeType.dictType }})
            </el-tag>
          </span>
        </div>
        <div class="toolbar-right">
          <el-button v-if="activeType" v-perm="'sys:dict:edit'" type="primary" size="small" icon="Plus" @click="openDataForm()">
            新增字典项
          </el-button>
        </div>
      </div>

      <el-table :data="items" v-loading="loadingItems" stripe size="small">
        <el-table-column prop="dictLabel" label="展示标签" width="130">
          <template #default="{ row }">
            <el-tag :type="row.tagType || 'info'" size="small">{{ row.dictLabel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="dictValue" label="字典键值" width="140" />
        <el-table-column prop="tagType" label="样式色" width="100" />
        <el-table-column prop="sortOrder" label="排序" width="75" />
        <el-table-column prop="status" label="状态" width="85">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button v-perm="'sys:dict:edit'" link type="primary" size="small" @click="openDataForm(row)">编辑</el-button>
            <el-popconfirm title="确认删除该字典项？" @confirm="deleteData(row.id)">
              <template #reference>
                <el-button v-perm="'sys:dict:edit'" link type="danger" size="small">删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- Type Dialog -->
    <el-dialog v-model="typeDialog" :title="editTypeId ? '编辑字典类型' : '新增字典类型'" width="440px">
      <el-form :model="typeForm" label-width="85px">
        <el-form-item label="字典名称" required>
          <el-input v-model="typeForm.dictName" placeholder="如 资产分类" />
        </el-form-item>
        <el-form-item label="类型编码" required>
          <el-input v-model="typeForm.dictType" :disabled="!!editTypeId" placeholder="如 asset_category" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="typeForm.remark" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialog = false">取消</el-button>
        <el-button type="primary" @click="saveType">保存</el-button>
      </template>
    </el-dialog>

    <!-- Data Dialog -->
    <el-dialog v-model="dataDialog" :title="editDataId ? '编辑字典项' : '新增字典项'" width="440px">
      <el-form :model="dataForm" label-width="85px">
        <el-form-item label="展示标签" required>
          <el-input v-model="dataForm.dictLabel" placeholder="如 GPU 算力卡" />
        </el-form-item>
        <el-form-item label="字典键值" required>
          <el-input v-model="dataForm.dictValue" placeholder="如 GPU_CARD" />
        </el-form-item>
        <el-form-item label="标签样式">
          <el-select v-model="dataForm.tagType" style="width: 100%">
            <el-option label="primary（蓝）" value="primary" />
            <el-option label="success（绿）" value="success" />
            <el-option label="warning（黄）" value="warning" />
            <el-option label="danger（红）" value="danger" />
            <el-option label="info（灰）" value="info" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="dataForm.sortOrder" :min="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="dataForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dataDialog = false">取消</el-button>
        <el-button type="primary" @click="saveData">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { dictApi } from '@/api'

const loadingTypes = ref(false)
const loadingItems = ref(false)
const types = ref<any[]>([])
const activeType = ref<any>(null)
const items = ref<any[]>([])

const typeDialog = ref(false)
const editTypeId = ref<number | null>(null)
const typeForm = reactive({ dictName: '', dictType: '', remark: '', status: 1 })

const dataDialog = ref(false)
const editDataId = ref<number | null>(null)
const dataForm = reactive({ dictType: '', dictLabel: '', dictValue: '', tagType: 'primary', sortOrder: 0, status: 1 })

async function loadTypes() {
  loadingTypes.value = true
  try {
    types.value = await dictApi.listTypes()
    if (!activeType.value && types.value.length > 0) {
      selectType(types.value[0])
    }
  } finally {
    loadingTypes.value = false
  }
}

async function selectType(row: any) {
  if (!row) return
  activeType.value = row
  loadingItems.value = true
  try {
    items.value = await dictApi.listData(row.dictType, true)
  } finally {
    loadingItems.value = false
  }
}

function openTypeForm(row?: any) {
  editTypeId.value = row ? row.id : null
  Object.assign(typeForm, {
    dictName: row?.dictName || '',
    dictType: row?.dictType || '',
    remark: row?.remark || '',
    status: row?.status ?? 1
  })
  typeDialog.value = true
}

async function saveType() {
  if (editTypeId.value) {
    await dictApi.updateType(editTypeId.value, typeForm)
  } else {
    await dictApi.createType(typeForm)
  }
  ElMessage.success('已保存')
  typeDialog.value = false
  loadTypes()
}

async function deleteType(id: number) {
  await dictApi.deleteType(id)
  ElMessage.success('已删除')
  if (activeType.value?.id === id) {
    activeType.value = null
    items.value = []
  }
  loadTypes()
}

function openDataForm(row?: any) {
  editDataId.value = row ? row.id : null
  Object.assign(dataForm, {
    dictType: activeType.value.dictType,
    dictLabel: row?.dictLabel || '',
    dictValue: row?.dictValue || '',
    tagType: row?.tagType || 'primary',
    sortOrder: row?.sortOrder ?? 0,
    status: row?.status ?? 1
  })
  dataDialog.value = true
}

async function saveData() {
  if (editDataId.value) {
    await dictApi.updateData(editDataId.value, dataForm)
  } else {
    await dictApi.createData(dataForm)
  }
  ElMessage.success('已保存')
  dataDialog.value = false
  selectType(activeType.value)
}

async function deleteData(id: number) {
  await dictApi.deleteData(id)
  ElMessage.success('已删除')
  selectType(activeType.value)
}

onMounted(loadTypes)
</script>

<style scoped>
.dict-grid {
  display: grid;
  grid-template-columns: 360px 1fr;
  gap: 16px;
}
@media (max-width: 960px) {
  .dict-grid {
    grid-template-columns: 1fr;
  }
}
</style>
