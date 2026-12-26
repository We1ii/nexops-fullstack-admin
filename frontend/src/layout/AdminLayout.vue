<template>
  <el-container class="admin-shell">
    <el-aside :width="collapsed ? '64px' : '232px'" class="sidebar">
      <div class="brand" @click="router.push('/dashboard')">
        <div class="brand-logo">N</div>
        <div v-if="!collapsed" class="brand-text">
          <div class="brand-title">NexOps</div>
          <div class="brand-sub">企业资产与工单平台</div>
        </div>
      </div>

      <el-menu
        :default-active="route.path"
        :collapse="collapsed"
        :collapse-transition="false"
        background-color="#0f172a"
        text-color="#94a3b8"
        active-text-color="#ffffff"
        router
        class="sidebar-menu"
      >
        <template v-for="menu in menus" :key="menu.id">
          <el-sub-menu v-if="menu.children && menu.children.length > 0" :index="menu.path || String(menu.id)">
            <template #title>
              <el-icon v-if="menu.icon"><component :is="menu.icon" /></el-icon>
              <span>{{ menu.menuName }}</span>
            </template>
            <el-menu-item
              v-for="child in menu.children"
              :key="child.id"
              :index="child.path || ''"
            >
              <el-icon v-if="child.icon"><component :is="child.icon" /></el-icon>
              <span>{{ child.menuName }}</span>
            </el-menu-item>
          </el-sub-menu>
          <el-menu-item v-else :index="menu.path || ''">
            <el-icon v-if="menu.icon"><component :is="menu.icon" /></el-icon>
            <span>{{ menu.menuName }}</span>
          </el-menu-item>
        </template>
      </el-menu>
    </el-aside>

    <el-container class="main-wrap">
      <el-header class="topbar">
        <div class="topbar-left">
          <el-button text @click="collapsed = !collapsed">
            <el-icon size="18"><Fold v-if="!collapsed" /><Expand v-else /></el-icon>
          </el-button>
          <span class="page-title">{{ route.meta.title || '工作台' }}</span>
        </div>

        <div class="topbar-right">
          <el-button type="primary" plain size="small" round @click="aiOpen = true">
            <el-icon style="margin-right: 4px"><MagicStick /></el-icon>
            AI 运维助手
          </el-button>

          <el-popover placement="bottom-end" :width="340" trigger="click" @show="loadNotices">
            <template #reference>
              <el-badge :value="unreadCount" :hidden="unreadCount === 0" class="notice-badge">
                <el-button circle text>
                  <el-icon size="18"><Bell /></el-icon>
                </el-button>
              </el-badge>
            </template>
            <div class="notice-pop">
              <div class="notice-head">
                <span>站内实时通知</span>
                <el-button v-if="unreadCount > 0" link type="primary" size="small" @click="readAll">全部已读</el-button>
              </div>
              <div v-if="notices.length === 0" class="notice-empty">暂无新通知</div>
              <div v-else class="notice-list">
                <div
                  v-for="n in notices"
                  :key="n.id"
                  :class="['notice-item', { unread: n.isRead === 0 }]"
                  @click="onNoticeClick(n)"
                >
                  <div class="notice-title">{{ n.title }}</div>
                  <div class="notice-content">{{ n.content }}</div>
                  <div class="notice-time">{{ n.createTime }}</div>
                </div>
              </div>
            </div>
          </el-popover>

          <el-tag type="info" effect="plain" size="small">
            {{ authStore.user?.department || '未分配部门' }}
          </el-tag>
          <el-tag type="primary" effect="light" size="small">
            {{ authStore.user?.roles?.join(' / ') }}
          </el-tag>
          <el-dropdown @command="handleCommand">
            <div class="user-trigger">
              <el-avatar :size="30" class="user-avatar">
                {{ authStore.user?.nickname?.slice(0, 1) || 'U' }}
              </el-avatar>
              <span class="user-name">{{ authStore.user?.nickname }}</span>
              <el-icon><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="swagger">OpenAPI 接口文档</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="workspace">
        <router-view />
      </el-main>
    </el-container>

    <AiCopilotDrawer ref="aiDrawerRef" v-model="aiOpen" />
  </el-container>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElNotification } from 'element-plus'
import { authApi, noticeApi } from '@/api'
import { useAuthStore } from '@/stores/auth'
import AiCopilotDrawer from '@/components/AiCopilotDrawer.vue'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const collapsed = ref(false)
const notices = ref<any[]>([])
const unreadCount = ref(0)
const aiOpen = ref(false)
const aiDrawerRef = ref<InstanceType<typeof AiCopilotDrawer> | null>(null)
let ws: WebSocket | null = null

const menus = computed(() => authStore.user?.menus || [])

async function loadNotices() {
  try {
    const res = await noticeApi.list()
    notices.value = res.records || []
    unreadCount.value = res.unreadCount || 0
  } catch {
    // ignore
  }
}

async function readAll() {
  await noticeApi.markAllRead()
  loadNotices()
}

async function onNoticeClick(n: any) {
  if (n.isRead === 0) {
    await noticeApi.markRead(n.id)
    n.isRead = 1
    unreadCount.value = Math.max(0, unreadCount.value - 1)
  }
  if (n.relatedTicketId) {
    router.push('/tickets')
  }
}

function connectWs() {
  if (!authStore.token) return
  const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  ws = new WebSocket(`${proto}//${window.location.host}/ws/notice?token=${authStore.token}`)
  ws.onmessage = (event) => {
    try {
      const msg = JSON.parse(event.data)
      notices.value.unshift(msg)
      unreadCount.value += 1
      ElNotification({
        title: msg.title || '新通知',
        message: msg.content,
        type: msg.noticeType === 'URGENT' ? 'warning' : 'info',
        duration: 5000
      })
    } catch {
      // ignore
    }
  }
}

async function handleCommand(cmd: string) {
  if (cmd === 'profile') {
    router.push('/profile')
  } else if (cmd === 'logout') {
    try {
      await authApi.logout()
    } catch {
      // ignore
    }
    ws?.close()
    authStore.logout()
    router.push('/login')
  } else if (cmd === 'swagger') {
    window.open('http://localhost:8080/swagger-ui.html', '_blank')
  }
}

const onAiDiagnoseEvent = async (e: Event) => {
  const detail = (e as CustomEvent).detail || {}
  aiOpen.value = true
  await nextTick()
  aiDrawerRef.value?.sendMessage(detail.question || '请诊断该工单', detail.ticketId)
}

onMounted(() => {
  loadNotices()
  connectWs()
  window.addEventListener('nexops:ai-diagnose', onAiDiagnoseEvent)
})

onBeforeUnmount(() => {
  ws?.close()
  window.removeEventListener('nexops:ai-diagnose', onAiDiagnoseEvent)
})
</script>

<style scoped>
.admin-shell {
  height: 100vh;
  overflow: hidden;
}
.sidebar {
  background: #0f172a;
  display: flex;
  flex-direction: column;
  transition: width 0.2s ease;
  border-right: 1px solid #1e293b;
}
.brand {
  height: 60px;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 16px;
  cursor: pointer;
  border-bottom: 1px solid #1e293b;
}
.brand-logo {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, #3b82f6, #6366f1);
  color: #fff;
  font-weight: 700;
  font-size: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.brand-title {
  color: #f8fafc;
  font-weight: 700;
  font-size: 16px;
  line-height: 1.2;
}
.brand-sub {
  color: #64748b;
  font-size: 11px;
}
.sidebar-menu {
  border-right: none;
  flex: 1;
  overflow-y: auto;
  padding-top: 8px;
}
.sidebar-menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(90deg, rgba(59, 130, 246, 0.22), rgba(99, 102, 241, 0.12));
  border-right: 3px solid #3b82f6;
}
.main-wrap {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.topbar {
  height: 60px;
  background: #ffffff;
  border-bottom: 1px solid #e2e8f0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
}
.topbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
}
.page-title {
  font-size: 16px;
  font-weight: 600;
  color: #0f172a;
}
.topbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}
.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 8px;
}
.user-trigger:hover {
  background: #f1f5f9;
}
.user-avatar {
  background: #3b82f6;
  color: #fff;
  font-weight: 600;
}
.user-name {
  font-size: 14px;
  color: #1e293b;
}
.workspace {
  background: #f4f6fa;
  padding: 20px;
  overflow-y: auto;
}
.notice-badge {
  margin-right: 4px;
}
.notice-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 600;
  padding-bottom: 10px;
  border-bottom: 1px solid #eef2f7;
}
.notice-empty {
  padding: 24px 0;
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
}
.notice-list {
  max-height: 320px;
  overflow-y: auto;
}
.notice-item {
  padding: 10px 8px;
  border-bottom: 1px solid #f1f5f9;
  cursor: pointer;
}
.notice-item:hover {
  background: #f8fafc;
}
.notice-item.unread {
  background: #eff6ff;
}
.notice-title {
  font-size: 13px;
  font-weight: 600;
  color: #0f172a;
}
.notice-content {
  font-size: 12px;
  color: #475569;
  margin-top: 2px;
}
.notice-time {
  font-size: 11px;
  color: #94a3b8;
  margin-top: 4px;
}
</style>
