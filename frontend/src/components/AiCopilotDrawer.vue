<template>
  <el-drawer
    :model-value="modelValue"
    @update:model-value="emit('update:modelValue', $event)"
    title="NexOps AIOps 智能运维助手"
    size="480px"
    :close-on-click-modal="true"
  >
    <div class="ai-wrap">
      <!-- 顶部引擎状态栏 -->
      <div class="ai-status-bar">
        <div class="status-left">
          <el-tag size="small" :type="engineStatus.mode === 'EXTERNAL_LLM_RAG' ? 'success' : 'primary'">
            {{ engineStatus.mode === 'EXTERNAL_LLM_RAG' ? '大模型 + RAG' : '本地 RAG + 实时工具' }}
          </el-tag>
          <span class="model-name">{{ engineStatus.model || 'NexOps-RAG-Copilot-v1' }}</span>
        </div>
        <el-button link size="small" type="info" @click="clearMessages" :disabled="streaming">清空对话</el-button>
      </div>

      <!-- 快捷提问标签 -->
      <div class="quick-prompts">
        <el-tag
          v-for="q in quickPrompts"
          :key="q"
          class="quick-tag"
          effect="plain"
          size="small"
          @click="sendMessage(q)"
        >
          {{ q }}
        </el-tag>
      </div>

      <!-- 对话记录区 -->
      <div ref="chatListRef" class="chat-list">
        <div v-if="messages.length === 0" class="welcome-box">
          <div class="welcome-title">你好，我是 NexOps AIOps 助手</div>
          <div class="welcome-sub">
            我已接入实时运维工具（拨测状态、工单 SLA、资产台账、JVM 监控）与内部知识库 RAG，可直接提问或点击上方快捷指令体验 SSE 流式诊断。
          </div>
        </div>

        <div v-for="(msg, idx) in messages" :key="idx" :class="['msg-row', msg.role]">
          <div class="msg-bubble">
            <!-- Agent Tool Calling & RAG 元数据 -->
            <div v-if="msg.role === 'assistant' && msg.tools && msg.tools.length > 0" class="tool-bar">
              <span class="tool-title">已调用工具：</span>
              <el-tag
                v-for="t in msg.tools"
                :key="t"
                size="small"
                type="warning"
                effect="light"
                class="tool-chip"
              >
                {{ t }}
              </el-tag>
            </div>

            <div v-if="msg.role === 'user'" class="msg-text">{{ msg.content }}</div>
            <div v-else class="msg-markdown md-body">
              <div v-html="renderMarkdown(msg.content)"></div>
              <span v-if="msg.streaming" class="cursor">▍</span>
            </div>

            <!-- 知识库引用 -->
            <div v-if="msg.role === 'assistant' && msg.citations && msg.citations.length > 0" class="citation-bar">
              <div class="citation-head">知识库 RAG 引用：</div>
              <div v-for="c in msg.citations" :key="c.id" class="citation-item">
                • 《{{ c.title }}》({{ c.category }})
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 底部输入框 -->
      <div class="input-bar">
        <el-input
          v-model="inputText"
          placeholder="输入运维问题，例如：现在有哪些异常服务或超时工单？"
          :disabled="streaming"
          @keyup.enter="sendMessage()"
        />
        <el-button type="primary" :loading="streaming" @click="sendMessage()">发送</el-button>
      </div>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { aiApi } from '@/api'
import { renderMarkdown } from '@/utils/markdown'

interface ChatMessage {
  role: 'user' | 'assistant'
  content: string
  tools?: string[]
  citations?: Array<{ id: number; title: string; category: string }>
  streaming?: boolean
}

defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', v: boolean): void }>()

const engineStatus = ref<any>({})
const messages = ref<ChatMessage[]>([])
const inputText = ref('')
const streaming = ref(false)
const chatListRef = ref<HTMLElement | null>(null)

const quickPrompts = [
  '生成当前系统运维巡检摘要',
  '哪些服务拨测异常？',
  '当前有哪些超时或紧急工单？',
  '查看 JVM 与连接池健康状态'
]

const scrollToBottom = async () => {
  await nextTick()
  if (chatListRef.value) {
    chatListRef.value.scrollTop = chatListRef.value.scrollHeight
  }
}

const loadStatus = async () => {
  try {
    engineStatus.value = await aiApi.status()
  } catch {
    engineStatus.value = { mode: 'LOCAL_RAG_ENGINE', model: 'NexOps-RAG-Copilot-v1' }
  }
}

const clearMessages = () => {
  messages.value = []
}

const sendMessage = async (presetPrompt?: string, ticketId?: number) => {
  if (streaming.value) return
  const text = (presetPrompt ?? inputText.value).trim()
  if (!text) return

  inputText.value = ''
  messages.value.push({ role: 'user', content: text })
  const assistantMsg: ChatMessage = {
    role: 'assistant',
    content: '',
    tools: [],
    citations: [],
    streaming: true
  }
  messages.value.push(assistantMsg)
  const assistantIndex = messages.value.length - 1
  streaming.value = true
  await scrollToBottom()

  try {
    const token = localStorage.getItem('nexops_token') || ''
    const resp = await fetch('/api/ai/chat/stream', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`
      },
      body: JSON.stringify({ question: text, ticketId: ticketId ?? null })
    })

    if (!resp.ok || !resp.body) {
      throw new Error(`HTTP ${resp.status}`)
    }

    const reader = resp.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''
    let currentEvent = 'message'

    while (true) {
      const { value, done } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      const lines = buffer.split(/\r?\n/)
      buffer = lines.pop() || ''

      for (const rawLine of lines) {
        const line = rawLine.trim()
        if (!line) {
          currentEvent = 'message'
          continue
        }
        if (line.startsWith('event:')) {
          currentEvent = line.slice(6).trim()
        } else if (line.startsWith('data:')) {
          const payloadStr = line.slice(5).trim()
          if (!payloadStr) continue
          try {
            const payload = JSON.parse(payloadStr)
            const target = messages.value[assistantIndex]
            if (currentEvent === 'meta') {
              target.tools = payload.tools || []
              target.citations = payload.citations || []
            } else if (currentEvent === 'chunk') {
              target.content += payload.text || ''
              await scrollToBottom()
            } else if (currentEvent === 'error') {
              target.content += `\n[错误] ${payload.message || '未知异常'}`
            }
          } catch {
            // ignore non-json heartbeat
          }
        }
      }
    }
  } catch (err: any) {
    messages.value[assistantIndex].content = `请求失败：${err?.message || '网络异常'}`
    ElMessage.error('AI 流式请求失败')
  } finally {
    messages.value[assistantIndex].streaming = false
    streaming.value = false
    await scrollToBottom()
  }
}

defineExpose({ sendMessage })

onMounted(loadStatus)
</script>

<style scoped>
.ai-wrap {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 96px);
}
.ai-status-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: 10px;
  border-bottom: 1px solid #f1f5f9;
}
.status-left {
  display: flex;
  align-items: center;
  gap: 8px;
}
.model-name {
  font-size: 12px;
  color: #64748b;
}
.quick-prompts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 10px 0;
}
.quick-tag {
  cursor: pointer;
}
.quick-tag:hover {
  border-color: #3b82f6;
  color: #2563eb;
}
.chat-list {
  flex: 1;
  overflow-y: auto;
  padding: 8px 4px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.welcome-box {
  background: #f8fafc;
  border: 1px dashed #cbd5e1;
  border-radius: 10px;
  padding: 16px;
  text-align: center;
  margin-top: 24px;
}
.welcome-title {
  font-size: 15px;
  font-weight: 700;
  color: #0f172a;
  margin-bottom: 6px;
}
.welcome-sub {
  font-size: 13px;
  color: #64748b;
  line-height: 1.6;
}
.msg-row {
  display: flex;
}
.msg-row.user {
  justify-content: flex-end;
}
.msg-row.assistant {
  justify-content: flex-start;
}
.msg-bubble {
  max-width: 92%;
  border-radius: 10px;
  padding: 10px 12px;
  font-size: 13px;
  line-height: 1.65;
}
.msg-row.user .msg-bubble {
  background: #2563eb;
  color: #ffffff;
}
.msg-row.assistant .msg-bubble {
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  color: #1e293b;
}
.msg-text {
  white-space: pre-wrap;
  word-break: break-word;
}
.tool-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  margin-bottom: 8px;
  padding-bottom: 6px;
  border-bottom: 1px dashed #e2e8f0;
}
.tool-title {
  font-size: 11px;
  color: #64748b;
}
.tool-chip {
  font-size: 11px;
}
.citation-bar {
  margin-top: 8px;
  padding-top: 6px;
  border-top: 1px dashed #e2e8f0;
  font-size: 12px;
  color: #475569;
}
.citation-head {
  font-weight: 600;
  margin-bottom: 2px;
}
.cursor {
  display: inline-block;
  color: #2563eb;
  animation: blink 1s infinite;
}
@keyframes blink {
  0%, 50% { opacity: 1; }
  51%, 100% { opacity: 0; }
}
.input-bar {
  display: flex;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid #f1f5f9;
}
</style>
