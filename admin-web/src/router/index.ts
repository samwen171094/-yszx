import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authEnabled } from '@/config/app'
import { getAdminProfile } from '@/api/auth'
import { useUserStore } from '@/store/user'
import { usePermissionStore } from '@/store/permission'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/login/LoginView.vue'),
    meta: { title: '登录', guestOnly: true }
  },
  {
    path: '/',
    component: () => import('@/layouts/AdminLayout.vue'),
    redirect: '/dashboard',
    meta: { requiresAuth: true },
    children: [
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/dashboard/DashboardView.vue'),
        meta: { title: '数据看板', group: '概览' }
      },
      {
        path: 'content/subjects',
        name: 'content-subjects',
        component: () => import('@/views/content/SubjectView.vue'),
        meta: { title: '学科管理', group: '内容管理' }
      },
      {
        path: 'content/courses',
        name: 'content-courses',
        component: () => import('@/views/content/CourseView.vue'),
        meta: { title: 'B站课程库', group: '内容管理' }
      },
      {
        path: 'content/questions',
        name: 'content-questions',
        component: () => import('@/views/content/QuestionView.vue'),
        meta: { title: '题库管理', group: '内容管理' }
      },
      {
        path: 'content/interview-bank',
        name: 'content-interview-bank',
        component: () => import('@/views/content/InterviewBankView.vue'),
        meta: { title: '面试题库管理', group: '内容管理' }
      },
      {
        path: 'content/routes',
        name: 'content-routes',
        component: () => import('@/views/content/RouteView.vue'),
        meta: { title: '学习路线', group: '内容管理' }
      },
      {
        path: 'students',
        name: 'students',
        component: () => import('@/views/student/StudentView.vue'),
        meta: { title: '学员管理', group: '学员管理' }
      },
      {
        path: 'system/users',
        name: 'system-users',
        component: () => import('@/views/system/UserView.vue'),
        meta: { title: '用户管理', group: '系统管理', permission: 'user:view' }
      },
      {
        path: 'system/roles',
        name: 'system-roles',
        component: () => import('@/views/system/RoleView.vue'),
        meta: { title: '角色管理', group: '系统管理', superAdminOnly: true }
      },
      {
        path: 'system/logs',
        name: 'system-logs',
        component: () => import('@/views/system/LogView.vue'),
        meta: { title: '操作日志', group: '系统管理', permission: 'system:log_view' }
      },
      {
        path: 'system/settings',
        name: 'system-settings',
        component: () => import('@/views/system/SettingView.vue'),
        meta: { title: '系统设置', group: '系统管理' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/common/NotFoundView.vue'),
    meta: { title: '页面不存在' }
  }
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach(async (to) => {
  const userStore = useUserStore()
  const permissionStore = usePermissionStore()
  const requiresAuth = to.matched.some((record) => record.meta.requiresAuth)
  const guestOnly = to.matched.some((record) => record.meta.guestOnly)

  document.title = to.meta.title
    ? `${to.meta.title} · 云枢智学管理后台`
    : '云枢智学管理后台'

  if (authEnabled && requiresAuth && !userStore.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  // 刷新页面后权限码只存在内存中，需按 /auth/profile 重新装载（A-A04）
  if (authEnabled && requiresAuth && userStore.isLoggedIn && !permissionStore.loaded) {
    try {
      const profile = await getAdminProfile()
      userStore.applyProfile(profile)
      permissionStore.setPermissions(profile.roleCode, profile.permissions)
    } catch {
      userStore.clearSession()
      permissionStore.clear()
      return { name: 'login', query: { redirect: to.fullPath } }
    }
  }

  // 直接输入 URL 时同样按权限码/超管限制拦截
  if (authEnabled && requiresAuth) {
    const requiredPermission = to.meta.permission as string | undefined
    const superAdminOnly = to.meta.superAdminOnly === true
    if (
      (superAdminOnly && !permissionStore.isSuperAdmin) ||
      (requiredPermission && !permissionStore.hasPermission(requiredPermission))
    ) {
      ElMessage.warning('没有访问该页面的权限')
      return { name: 'dashboard' }
    }
  }

  if (authEnabled && guestOnly && userStore.isLoggedIn) {
    return { name: 'dashboard' }
  }
  return true
})

export default router
