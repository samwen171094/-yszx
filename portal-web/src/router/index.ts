import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useUserStore } from '@/store/user'

const PlaceholderView = () => import('@/views/common/PlaceholderView.vue')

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
        component: PlaceholderView,
        meta: { title: '题库中心', module: '题库浏览' }
      },
      {
        path: 'practice',
        name: 'practice',
        component: PlaceholderView,
        meta: { title: '刷题练习', module: '学习训练', requiresAuth: true }
      },
      {
        path: 'wrong-book',
        name: 'wrong-book',
        component: PlaceholderView,
        meta: { title: '错题本', module: '学习训练', requiresAuth: true }
      },
      {
        path: 'routes',
        name: 'routes',
        component: PlaceholderView,
        meta: { title: '学习路线', module: '学习训练' }
      },
      {
        path: 'interview',
        name: 'interview',
        component: PlaceholderView,
        meta: { title: 'AI 模拟面试', module: 'AI 面试', requiresAuth: true }
      },
      {
        path: 'profile',
        name: 'profile',
        component: PlaceholderView,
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

router.beforeEach((to) => {
  const userStore = useUserStore()
  const requiresAuth = to.matched.some((record) => record.meta.requiresAuth)
  const guestOnly = to.matched.some((record) => record.meta.guestOnly)

  document.title = to.meta.title ? `${to.meta.title} · 云枢智学` : '云枢智学'

  if (requiresAuth && !userStore.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (guestOnly && userStore.isLoggedIn) {
    return { name: 'home' }
  }
  return true
})

export default router
