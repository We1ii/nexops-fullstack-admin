import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import AdminLayout from '@/layout/AdminLayout.vue'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/LoginView.vue'),
    meta: { public: true, title: '登录' }
  },
  {
    path: '/',
    component: AdminLayout,
    redirect: '/dashboard',
    children: [
      {
        path: '/dashboard',
        name: 'Dashboard',
        component: () => import('@/views/DashboardView.vue'),
        meta: { title: '数据驾驶舱', perm: 'dashboard:view' }
      },
      {
        path: '/tickets',
        name: 'Tickets',
        component: () => import('@/views/TicketsView.vue'),
        meta: { title: '工单中心', perm: 'ticket:list' }
      },
      {
        path: '/assets',
        name: 'Assets',
        component: () => import('@/views/AssetsView.vue'),
        meta: { title: 'IT 资产管理', perm: 'asset:list' }
      },
      {
        path: '/kb',
        name: 'KnowledgeBase',
        component: () => import('@/views/KnowledgeBaseView.vue'),
        meta: { title: '运维知识库', perm: 'kb:list' }
      },
      {
        path: '/system/users',
        name: 'SystemUsers',
        component: () => import('@/views/SystemUsersView.vue'),
        meta: { title: '用户管理', perm: 'sys:user:list' }
      },
      {
        path: '/system/roles',
        name: 'SystemRoles',
        component: () => import('@/views/SystemRolesView.vue'),
        meta: { title: '角色权限', perm: 'sys:role:list' }
      },
      {
        path: '/system/audit',
        name: 'SystemAudit',
        component: () => import('@/views/AuditLogsView.vue'),
        meta: { title: '审计日志', perm: 'sys:audit:list' }
      },
      {
        path: '/system/depts',
        name: 'SystemDepts',
        component: () => import('@/views/SystemDeptsView.vue'),
        meta: { title: '部门架构', perm: 'sys:dept:list' }
      },
      {
        path: '/system/dicts',
        name: 'SystemDicts',
        component: () => import('@/views/SystemDictsView.vue'),
        meta: { title: '数据字典', perm: 'sys:dict:list' }
      },
      {
        path: '/system/online',
        name: 'SystemOnline',
        component: () => import('@/views/OnlineUsersView.vue'),
        meta: { title: '在线用户', perm: 'sys:user:list' }
      },
      {
        path: '/system/monitor',
        name: 'SystemMonitor',
        component: () => import('@/views/SystemMonitorView.vue'),
        meta: { title: '运行监控', perm: 'sys:monitor:view' }
      },
      {
        path: '/profile',
        name: 'Profile',
        component: () => import('@/views/ProfileView.vue'),
        meta: { title: '个人中心' }
      },
      {
        path: '/announcements',
        name: 'Announcements',
        component: () => import('@/views/AnnouncementsView.vue'),
        meta: { title: '运维公告', perm: 'notice:list' }
      },
      {
        path: '/oncall',
        name: 'Oncall',
        component: () => import('@/views/OncallView.vue'),
        meta: { title: '运维值班', perm: 'oncall:list' }
      },
      {
        path: '/inspections',
        name: 'Inspections',
        component: () => import('@/views/InspectionsView.vue'),
        meta: { title: '设备巡检', perm: 'inspect:list' }
      },
      {
        path: '/certs',
        name: 'Certs',
        component: () => import('@/views/CertsView.vue'),
        meta: { title: '证书监控', perm: 'cert:list' }
      },
      {
        path: '/releases',
        name: 'Releases',
        component: () => import('@/views/ReleasesView.vue'),
        meta: { title: '发布审批', perm: 'release:list' }
      },
      {
        path: '/probes',
        name: 'Probes',
        component: () => import('@/views/ProbesView.vue'),
        meta: { title: '服务拨测', perm: 'probe:list' }
      },
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/dashboard'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to, _from, next) => {
  const auth = useAuthStore()
  if (to.meta.public) {
    if (auth.token && to.path === '/login') {
      return next('/dashboard')
    }
    return next()
  }

  if (!auth.token) {
    return next('/login')
  }

  if (!auth.user) {
    try {
      await auth.fetchMe()
    } catch {
      auth.logout()
      return next('/login')
    }
  }

  const requiredPerm = to.meta.perm as string | undefined
  if (requiredPerm && !auth.hasPerm(requiredPerm)) {
    return next('/dashboard')
  }
  next()
})

export default router
