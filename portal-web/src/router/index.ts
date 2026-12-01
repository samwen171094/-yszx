import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useUserStore } from '@/store/user'

const PlaceholderView = () => import('@/views/common/PlaceholderView.vue')

/**
 * 学员端路由：
 * - 除首页 / 题库浏览 / 账号页外均需登录（需求 §2 角色表、04 §4 公开接口口径）；
 * - 学习路线、刷题练习、AI 面试等模块页面本期为占位页，后续阶段逐个替换。
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/',
    component: () => import('@/layouts/DefaultLayout.vue'),
    children: [
      {
        path: '',
        name: 'home',
        component: () => import('@/views/home/HomeView.vue'),
        meta: { title: '首页' }
      },
      {
        path: 'questions',
        name: 'questions',
        component: () => import('@/views/questions/QuestionsView.vue'),
        meta: { title: '题库中心', module: '题库浏览' }
      },
      {
        path: 'practice',
        name: 'practice',
        component: () => import('@/views/practice/PracticeView.vue'),
        meta: { title: '刷题练习', module: '学习训练', requiresAuth: true }
      },
      {
        path: 'wrong-book',
        name: 'wrong-book',
        component: () => import('@/views/wrongbook/WrongBookView.vue'),
        meta: { title: '错题本', module: '学习训练', requiresAuth: true }
      },
      {
        path: 'routes',
        name: 'routes',
        component: () => import('@/views/routes/RoutesView.vue'),
        meta: { title: '学习路线', module: '学习训练', requiresAuth: true }
      },
      {
        path: 'interview',
        name: 'interview',
        component: () => import('@/views/interview/InterviewConfigView.vue'),
        meta: { title: 'AI 面试', module: 'AI 面试', requiresAuth: true }
      },
      {
        path: 'interview/session',
        name: 'interview-session',
        component: () => import('@/views/interview/InterviewSessionView.vue'),
        meta: { title: 'AI 模拟面试', module: 'AI 面试', requiresAuth: true }
      },
      {
        path: 'interview/report/:id',
        name: 'interview-report',
        component: () => import('@/views/interview/InterviewReportView.vue'),
        meta: { title: '面试报告', module: 'AI 面试', requiresAuth: true }
      },
      {
        path: 'interview-history',
        name: 'interview-history',
        component: () => import('@/views/interview/InterviewHistoryView.vue'),
        meta: { title: '面试记录', module: 'AI 面试', requiresAuth: true }
      },
      {
        path: 'profile',
        name: 'profile',
        component: () => import('@/views/profile/ProfileView.vue'),
        meta: { title: '个人中心', module: '个人中心', requiresAuth: true }
      }
    ]
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/auth/LoginView.vue'),
    meta: { title: '登录', guestOnly: true }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/auth/RegisterView.vue'),
    meta: { title: '注册', module: '账号', guestOnly: true }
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

// 仅做前端导航控制（登录态跳转）；页面标题由 App.vue 统一维护（D4-23）
router.beforeEach((to) => {
  const userStore = useUserStore()
  const requiresAuth = to.matched.some((record) => record.meta.requiresAuth)
  const guestOnly = to.matched.some((record) => record.meta.guestOnly)

  if (requiresAuth && !userStore.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (guestOnly && userStore.isLoggedIn) {
    return { name: 'home' }
  }
  return true
})

export default router
