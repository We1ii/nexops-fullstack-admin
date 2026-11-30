<template>
  <div class="page-container">
    <div class="card-panel">
      <div class="toolbar">
        <div class="toolbar-left">
          <el-input v-model="query.keyword" placeholder="搜索标题 / 标签 / 排障关键词" clearable style="width: 260px" @keyup.enter="loadList" />
          <el-select v-model="query.category" placeholder="文档分类" clearable style="width: 140px" @change="loadList">
            <el-option label="故障排障" value="INCIDENT" />
            <el-option label="变更规范" value="CHANGE" />
            <el-option label="资产运维" value="ASSET_REQUEST" />
            <el-option label="权限安全" value="ACCESS" />
          </el-select>
          <el-button type="primary" plain @click="loadList">检索</el-button>
        </div>
        <div class="toolbar-right">
          <el-button v-perm="'kb:edit'" type="primary" icon="Plus" @click="openEditor()">新建知识文档</el-button>
        </div>
      </div>

      <el-table :data="rows" v-loading="loading" stripe>
        <el-table-column prop="title" label="文档标题" min-width="240">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="openReader(row.id)">{{ row.title }}</el-link>
            <el-tag v-if="row.sourceTicketNo" size="small" type="success" effect="plain" style="margin-left: 8px">
              源自工单 {{ row.sourceTicketNo }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="category" label="分类" width="110">
          <template #default="{ row }">{{ categoryMap[row.category] || row.category }}</template>
        </el-table-column>
        <el-table-column prop="tags" label="标签" min-width="180">
          <template #default="{ row }">
            <el-tag
              v-for="tag in splitTags(row.tags)"
              :key="tag"
              size="small"
              type="info"
              style="margin-right: 6px"
            >
              {{ tag }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="authorName" label="作者" width="95" />
        <el-table-column prop="viewCount" label="阅读量" width="85" />
        <el-table-column prop="updateTime" label="最近更新" width="165" />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openReader(row.id)">阅读</el-button>
            <el-button v-perm="'kb:edit'" link type="primary" @click="openEditor(row)">编辑</el-button>
            <el-popconfirm title="确认删除该知识文档？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button v-perm="'kb:edit'" link type="danger">删除</el-button>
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

    <!-- Article Reader Drawer -->
    <el-drawer v-model="readerVisible" :title="activeArticle?.title || '知识文档'" size="640px">
      <template v-if="activeArticle">
        <div class="reader-meta">
          <el-tag size="small">{{ categoryMap[activeArticle.category] || activeArticle.category }}</el-tag>
          <el-tag v-if="activeArticle.sourceTicketNo" size="small" type="success">
            工单沉淀：{{ activeArticle.sourceTicketNo }}
          </el-tag>
          <span>作者：{{ activeArticle.authorName }}</span>
          <span>阅读量：{{ activeArticle.viewCount }}</span>
          <span>更新：{{ activeArticle.updateTime }}</span>
        </div>
        <pre class="reader-content">{{ activeArticle.content }}</pre>
      </template>
    </el-drawer>

    <!-- Create / Edit Dialog -->
    <el-dialog v-model="editorVisible" :title="editId ? '编辑知识库文档' : '新建知识库文档'" width="680px">
      <el-form :model="form" label-width="85px">
        <el-form-item label="文档标题" required>
          <el-input v-model="form.title" placeholder="如：Redis 内存飙升应急排查手册" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="文档分类">
              <el-select v-model="form.category" style="width: 100%">
                <el-option label="故障排障" value="INCIDENT" />
                <el-option label="变更规范" value="CHANGE" />
                <el-option label="资产运维" value="ASSET_REQUEST" />
                <el-option label="权限安全" value="ACCESS" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="标签">
              <el-input v-model="form.tags" placeholder="多个标签用逗号分隔" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="正文(MD)" required>
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="12"
            placeholder="支持 Markdown 格式编写排查步骤、根因分析与预防措施..."
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editorVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存发布</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { kbApi } from '@/api'

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ current: 1, size: 10, keyword: '', category: '' })

const readerVisible = ref(false)
const activeArticle = ref<any>(null)

const editorVisible = ref(false)
const editId = ref<number | null>(null)
const form = reactive({ title: '', category: 'INCIDENT', tags: '', content: '' })

const categoryMap: Record<string, string> = {
  INCIDENT: '故障排障',
  CHANGE: '变更规范',
  ASSET_REQUEST: '资产运维',
  ACCESS: '权限安全'
}

const splitTags = (t?: string) => (t ? t.split(/[,，]/).map((s) => s.trim()).filter(Boolean) : [])

async function loadList() {
  loading.value = true
  try {
    const res = await kbApi.page(query)
    rows.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function openReader(id: number) {
  activeArticle.value = await kbApi.detail(id)
  readerVisible.value = true
  loadList()
}

function openEditor(row?: any) {
  editId.value = row ? row.id : null
  Object.assign(form, {
    title: row?.title || '',
    category: row?.category || 'INCIDENT',
    tags: row?.tags || '',
    content: row?.content || ''
  })
  editorVisible.value = true
}

async function handleSave() {
  if (!form.title.trim() || !form.content.trim()) {
    ElMessage.warning('请填写标题和正文内容')
    return
  }
  saving.value = true
  try {
    if (editId.value) {
      await kbApi.update(editId.value, form)
      ElMessage.success('文档已更新')
    } else {
      await kbApi.create(form)
      ElMessage.success('文档已发布')
    }
    editorVisible.value = false
    loadList()
  } finally {
    saving.value = false
  }
}

async function handleDelete(id: number) {
  await kbApi.delete(id)
  ElMessage.success('已删除')
  loadList()
}

onMounted(loadList)
</script>

<style scoped>
.reader-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: #64748b;
  padding-bottom: 14px;
  border-bottom: 1px solid #eef2f7;
  margin-bottom: 16px;
}
.reader-content {
  white-space: pre-wrap;
  word-break: break-word;
  font-family: inherit;
  font-size: 14px;
  line-height: 1.75;
  color: #1e293b;
  background: #f8fafc;
  padding: 18px;
  border-radius: 10px;
  border: 1px solid #e2e8f0;
  margin: 0;
}
</style>
