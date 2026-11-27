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
      }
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
