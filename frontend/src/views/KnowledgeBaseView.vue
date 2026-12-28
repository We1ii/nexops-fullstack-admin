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
        <div class="toolbar-right" style="display: flex; gap: 10px">
          <el-button v-perm="'kb:edit'" type="success" plain icon="Upload" @click="openImportDialog">
            上传文档 (MD/TXT/PDF)
          </el-button>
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
        <div class="reader-content md-body" v-html="renderMarkdown(activeArticle.content)"></div>
      </template>
    </el-drawer>

    <!-- Upload MD/TXT/PDF Dialog -->
    <el-dialog v-model="importVisible" title="批量上传解析文档入库（最多 5 个，供 AI RAG 实时检索）" width="560px">
      <el-form :model="importForm" label-width="85px">
        <el-form-item label="选择文件" required>
          <el-upload
            drag
            multiple
            :auto-upload="false"
            :limit="5"
            accept=".md,.txt,.pdf"
            :on-change="handleFileChange"
            :on-remove="handleFileRemove"
            :on-exceed="handleExceed"
            :file-list="uploadFileList"
            style="width: 100%"
          >
            <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
            <div class="el-upload__text">拖拽最多 5 个文件到此处，或 <em>点击批量选择</em></div>
            <template #tip>
              <div class="el-upload__tip">
                支持 .md / .txt / .pdf，单次最多 5 个文件（已选 {{ uploadFileList.length }} / 5）
              </div>
            </template>
          </el-upload>
        </el-form-item>
        <el-form-item v-if="uploadFileList.length <= 1" label="自定义标题">
          <el-input v-model="importForm.title" placeholder="留空则默认使用文件名（多文件时自动用各自文件名）" />
        </el-form-item>
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="文档分类">
              <el-select v-model="importForm.category" style="width: 100%">
                <el-option label="故障排障" value="INCIDENT" />
                <el-option label="变更规范" value="CHANGE" />
                <el-option label="资产运维" value="ASSET_REQUEST" />
                <el-option label="权限安全" value="ACCESS" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="标签">
              <el-input v-model="importForm.tags" placeholder="如：K8s,排障" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="importVisible = false">取消</el-button>
        <el-button type="primary" :loading="importing" @click="handleImport">解析并入库</el-button>
      </template>
    </el-dialog>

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
import { renderMarkdown } from '@/utils/markdown'

const loading = ref(false)
const saving = ref(false)
const importing = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const query = reactive({ current: 1, size: 10, keyword: '', category: '' })

const readerVisible = ref(false)
const activeArticle = ref<any>(null)

const editorVisible = ref(false)
const editId = ref<number | null>(null)
const form = reactive({ title: '', category: 'INCIDENT', tags: '', content: '' })

const importVisible = ref(false)
const uploadFileList = ref<any[]>([])
const importForm = reactive({ title: '', category: 'INCIDENT', tags: '' })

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

function openImportDialog() {
  uploadFileList.value = []
  Object.assign(importForm, { title: '', category: 'INCIDENT', tags: '' })
  importVisible.value = true
}

function handleFileChange(_uploadFile: any, fileList: any[]) {
  uploadFileList.value = fileList.slice(0, 5)
}

function handleFileRemove(_uploadFile: any, fileList: any[]) {
  uploadFileList.value = fileList
}

function handleExceed() {
  ElMessage.warning('单次最多只能上传 5 个文档')
}

async function handleImport() {
  const rawFiles = uploadFileList.value.map((f) => f.raw).filter(Boolean) as File[]
  if (rawFiles.length === 0) {
    ElMessage.warning('请先选择 .md / .txt / .pdf 文件')
    return
  }
  importing.value = true
  try {
    if (rawFiles.length === 1) {
      await kbApi.importFile(rawFiles[0], importForm.title, importForm.category, importForm.tags)
      ElMessage.success('文档解析入库成功，AI RAG 已可实时检索！')
    } else {
      const res = await kbApi.importFiles(rawFiles, importForm.category, importForm.tags)
      if (res.failCount > 0) {
        ElMessage.warning(`共解析 ${res.total} 个文档：成功 ${res.successCount}，失败 ${res.failCount}（${res.errors.join('；')}）`)
      } else {
        ElMessage.success(`批量解析成功：共入库 ${res.successCount} 个文档，AI RAG 已可实时检索！`)
      }
    }
    importVisible.value = false
    loadList()
  } finally {
    importing.value = false
  }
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
