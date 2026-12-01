<template>
  <div class="page-container">
    <div class="card-panel">
      <!-- 顶部搜索与发布栏 -->
      <div class="toolbar">
        <div class="toolbar-left">
          <el-input
            v-model="query.keyword"
            placeholder="搜索公告标题"
            clearable
            style="width: 240px"
            @keyup.enter="loadList"
          />
          <el-select v-model="query.level" placeholder="公告级别" clearable style="width: 130px" @change="loadList">
            <el-option label="普通 (INFO)" value="INFO" />
            <el-option label="重要 (WARNING)" value="WARNING" />
            <el-option label="紧急 (URGENT)" value="URGENT" />
          </el-select>
          <el-button type="primary" plain @click="loadList">查询</el-button>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'notice:edit'" type="primary" icon="Plus" @click="openForm()">发布公告</el-button>
        </div>
      </div>

      <!-- 公告列表 -->
      <el-table :data="rows" v-loading="loading" stripe>
        <el-table-column prop="title" label="公告标题" min-width="260">
          <template #default="{ row }">
            <el-tag v-if="row.pinned === 1" type="danger" effect="dark" size="small" style="margin-right: 6px">
              置顶
            </el-tag>
            <el-link type="primary" :underline="false" @click="openDetail(row)">{{ row.title }}</el-link>
          </template>
        </el-table-column>
        <el-table-column prop="level" label="级别" width="100">
          <template #default="{ row }">
            <el-tag :type="levelTag(row.level)" size="small">{{ levelLabel(row.level) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="95">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '已发布' : '草稿' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="authorName" label="发布人" width="100" />
        <el-table-column prop="createTime" label="发布时间" width="170" />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">查看</el-button>
            <el-button v-perm="'notice:edit'" link type="primary" @click="openForm(row)">编辑</el-button>
            <el-popconfirm title="确认删除该公告？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button v-perm="'notice:edit'" link type="danger">删除</el-button>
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

    <!-- 查看公告详情弹窗 -->
    <el-dialog v-model="detailVisible" :title="currentItem?.title" width="560px">
      <div v-if="currentItem">
        <div style="margin-bottom: 12px; color: #64748b; font-size: 13px">
          发布人：{{ currentItem.authorName }} · 发布时间：{{ currentItem.createTime }}
        </div>
        <div style="white-space: pre-wrap; line-height: 1.7; background: #f8fafc; padding: 14px; border-radius: 8px">
          {{ currentItem.content }}
        </div>
      </div>
    </el-dialog>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="editId ? '编辑公告' : '发布公告'" width="560px">
      <el-form :model="form" label-width="85px">
        <el-form-item label="公告标题" required>
          <el-input v-model="form.title" placeholder="请输入公告标题" />
        </el-form-item>
        <el-form-item label="重要级别">
          <el-radio-group v-model="form.level">
            <el-radio-button value="INFO">普通</el-radio-button>
            <el-radio-button value="WARNING">重要</el-radio-button>
            <el-radio-button value="URGENT">紧急</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="是否置顶">
          <el-switch v-model="form.pinned" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="发布状态">
          <el-switch
            v-model="form.status"
            :active-value="1"
            :inactive-value="0"
            active-text="立即发布"
            inactive-text="存为草稿"
          />
        </el-form-item>
        <el-form-item label="公告正文" required>
          <el-input v-model="form.content" type="textarea" :rows="6" placeholder="请输入公告详细内容..." />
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
import { announcementApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ current: 1, size: 10, keyword: '', level: '' })

const detailVisible = ref(false)
const currentItem = ref<any>(null)

const dialogVisible = ref(false)
const editId = ref<number | null>(null)
const form = reactive({
  title: '',
  content: '',
  level: 'INFO',
  pinned: 0,
  status: 1
})

const levelLabel = (l: string) => (l === 'URGENT' ? '紧急' : l === 'WARNING' ? '重要' : '普通')
const levelTag = (l: string) => (l === 'URGENT' ? 'danger' : l === 'WARNING' ? 'warning' : 'primary')

async function loadList() {
  loading.value = true
  try {
    const res = await announcementApi.page(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function openDetail(row: any) {
  currentItem.value = row
  detailVisible.value = true
}

function openForm(row?: any) {
  editId.value = row ? row.id : null
  Object.assign(form, {
    title: row?.title || '',
    content: row?.content || '',
    level: row?.level || 'INFO',
    pinned: row?.pinned ?? 0,
    status: row?.status ?? 1
  })
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.title.trim() || !form.content.trim()) {
    ElMessage.warning('请填写公告标题和正文')
    return
  }
  saving.value = true
  try {
    if (editId.value) {
      await announcementApi.update(editId.value, form)
      ElMessage.success('公告已更新')
    } else {
      await announcementApi.create(form)
      ElMessage.success('公告已发布')
    }
    dialogVisible.value = false
    loadList()
  } finally {
    saving.value = false
  }
}

async function handleDelete(id: number) {
  await announcementApi.delete(id)
  ElMessage.success('已删除')
  loadList()
}

onMounted(loadList)
</script>