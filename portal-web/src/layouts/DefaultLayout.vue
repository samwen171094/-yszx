<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { logout } from '@/api/auth'
import { useUserStore } from '@/store/user'
import { useSiteStore } from '@/store/site'

const router = useRouter()
const userStore = useUserStore()
const siteStore = useSiteStore()

/** 管理端入口地址（需求 §3.1：进入管理端登录页，两端账号体系独立、需单独登录） */
const adminLoginUrl = `${import.meta.env.VITE_ADMIN_BASE_URL || '/admin'}/login`

// 导航栏（需求 §3.1）：首页 ｜ 学习路线 ｜ 题库 ｜ AI面试
const navItems = [
  { label: '首页', to: '/' },
  { label: '学习路线', to: '/routes' },
  { label: '题库', to: '/questions' },
  { label: 'AI面试', to: '/interview' }
]

/** 退出登录（P-A08 幂等）：服务端拉黑令牌后清本地登录态 */
async function handleLogout() {
  try {
    await logout(userStore.refreshToken)
  } catch {
    // 接口失败也继续清理本地登录态，保证退出可用
  }
  userStore.clearSession()
  ElMessage.success('已退出登录')
  router.push('/')
}

/** 页脚「支持 / 关于」两组外链本期为占位，不开发对应页面（需求 §3.1） */
function handlePlaceholderLink() {
  ElMessage.info('该页面本期为占位链接，暂未开放')
}

/** 跳转管理端（独立部署的管理后台登录页） */
function goAdmin() {
  window.location.assign(adminLoginUrl)
}
</script>

<template>
  <div class="portal-shell">
    <header class="site-header">
      <div class="header-inner">
        <router-link to="/" class="brand">
          <img
            v-if="siteStore.displayLogoUrl"
            :src="siteStore.displayLogoUrl"
            class="brand-logo"
            alt=""
            @error="siteStore.onLogoError"
          />
          <span v-else class="brand-mark" aria-hidden="true"></span>
          <span class="brand-name">{{ siteStore.siteName }}</span>
        </router-link>

        <nav class="site-nav">
          <router-link
            v-for="item in navItems"
            :key="item.to"
            :to="item.to"
            class="nav-link"
            exact-active-class="is-active"
          >
            {{ item.label }}
          </router-link>
        </nav>

        <div class="header-actions">
          <template v-if="userStore.isLoggedIn">
            <el-dropdown trigger="click">
              <span class="user-entry">
                <el-avatar :size="32" :src="userStore.userInfo?.avatar || undefined">
                  {{ userStore.userInfo?.nickname?.slice(0, 1) || '学' }}
                </el-avatar>
                <span class="user-name">{{ userStore.userInfo?.nickname || '学员' }}</span>
                <el-icon class="caret"><ArrowDown /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item @click="router.push('/profile')">个人中心</el-dropdown-item>
                  <el-dropdown-item @click="router.push('/wrong-book')">我的错题</el-dropdown-item>
                  <el-dropdown-item @click="router.push('/interview-history')">面试记录</el-dropdown-item>
                  <!-- 「管理后台」仅后台账号登录学员端时显示（需求 §3.1） -->
                  <template v-if="userStore.isAdmin">
                    <el-dropdown-item divided @click="goAdmin">管理后台</el-dropdown-item>
                  </template>
                  <el-dropdown-item divided @click="handleLogout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <router-link to="/login" class="login-link">登录</router-link>
            <el-button type="primary" round @click="router.push('/register')">注册</el-button>
          </template>
        </div>
      </div>
    </header>

    <main class="site-main">
      <router-view />
    </main>

    <footer class="site-footer">
      <div class="footer-inner">
        <div class="footer-content">
          <div class="footer-brand">
            <h3>
              <img
                v-if="siteStore.displayLogoUrl"
                :src="siteStore.displayLogoUrl"
                class="brand-logo"
                alt=""
                @error="siteStore.onLogoError"
              />
              <span v-else class="brand-mark" aria-hidden="true"></span>
              {{ siteStore.siteName }}
            </h3>
            <p>{{ siteStore.siteDescription }}</p>
          </div>

          <div class="footer-links">
            <h4>产品</h4>
            <ul>
              <li><router-link to="/routes">学习路线</router-link></li>
              <li><router-link to="/questions">题库</router-link></li>
              <li><router-link to="/interview">AI面试</router-link></li>
            </ul>
          </div>

          <div class="footer-links">
            <h4>支持</h4>
            <ul>
              <li><a href="javascript:;" @click="handlePlaceholderLink">帮助中心</a></li>
              <li><a href="javascript:;" @click="handlePlaceholderLink">意见反馈</a></li>
              <li><a href="javascript:;" @click="handlePlaceholderLink">联系我们</a></li>
            </ul>
          </div>

          <div class="footer-links">
            <h4>关于</h4>
            <ul>
              <li><a href="javascript:;" @click="handlePlaceholderLink">关于我们</a></li>
              <li><a href="javascript:;" @click="handlePlaceholderLink">用户协议</a></li>
              <li><a href="javascript:;" @click="handlePlaceholderLink">隐私政策</a></li>
            </ul>
          </div>
        </div>

        <div class="footer-bottom">
          <p>© {{ new Date().getFullYear() }} {{ siteStore.siteName }} 版权所有 | 京ICP备XXXXXXXX号</p>
          <p class="footer-admin-entry">
            <a :href="adminLoginUrl" title="管理后台入口">⚙ 管理后台</a>
          </p>
        </div>
      </div>
    </footer>
  </div>
</template>

<style scoped lang="scss">
.portal-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--bg-color);
}

/* ===================== 导航栏 ===================== */
.site-header {
  position: sticky;
  top: 0;
  z-index: 20;
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid var(--border-light);
}

.header-inner {
  display: flex;
  align-items: center;
  gap: 32px;
  height: 64px;
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 24px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--text-primary);
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 1px;
  white-space: nowrap;
}

.brand-logo {
  width: 28px;
  height: 28px;
  object-fit: contain;
  border-radius: 6px;
}

.brand .brand-mark {
  font-size: 26px;
}

.site-nav {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
  min-width: 0;
  overflow-x: auto;

  &::-webkit-scrollbar {
    display: none;
  }
}

.nav-link {
  padding: 8px 16px;
  border-radius: var(--radius-round);
  color: var(--text-regular);
  white-space: nowrap;

  &:hover {
    color: var(--primary-color);
    background: #ecf5ff;
  }

  &.is-active {
    color: var(--primary-color);
    background: #ecf5ff;
    font-weight: 600;
  }
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 14px;
  white-space: nowrap;
}

.login-link {
  color: var(--text-regular);

  &:hover {
    color: var(--primary-color);
  }
}

.user-entry {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: var(--text-regular);

  .caret {
    font-size: 12px;
    color: var(--text-secondary);
  }
}

.user-name {
  max-width: 96px;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ===================== 主内容 ===================== */
.site-main {
  flex: 1;
  width: 100%;
}

/* ===================== 页脚 ===================== */
.site-footer {
  background: var(--bg-dark);
  padding: 60px 0 30px;
  color: rgba(255, 255, 255, 0.7);
}

.footer-inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 24px;
}

.footer-content {
  display: grid;
  grid-template-columns: 2fr 1fr 1fr 1fr;
  gap: 40px;
  margin-bottom: 40px;
}

.footer-brand h3 {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #fff;
  font-size: 24px;
  margin-bottom: 16px;

  .brand-logo {
    width: 28px;
    height: 28px;
    border-radius: 6px;
    background: rgba(255, 255, 255, 0.12);
  }

  .brand-mark {
    font-size: 24px;
  }
}

.footer-brand p {
  font-size: 14px;
  line-height: 1.8;
  max-width: 360px;
}

.footer-links h4 {
  color: #fff;
  font-size: 16px;
  margin-bottom: 20px;
}

.footer-links ul {
  display: flex;
  flex-direction: column;
  gap: 12px;
  list-style: none;
  padding: 0;
  margin: 0;
}

.footer-links a {
  color: rgba(255, 255, 255, 0.6);
  font-size: 14px;

  &:hover {
    color: #fff;
  }
}

.footer-bottom {
  padding-top: 30px;
  border-top: 1px solid rgba(255, 255, 255, 0.1);
  text-align: center;
  font-size: 13px;

  p {
    margin: 0;
  }
}

.footer-admin-entry {
  margin-top: 6px !important;
  font-size: 12px;

  a {
    color: #909399;
    text-decoration: none;
    opacity: 0.5;
    transition: opacity 0.2s;

    &:hover {
      opacity: 1;
    }
  }
}

/* ===================== 响应式 ===================== */
@media (max-width: 1024px) {
  .footer-content {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 900px) {
  .header-inner {
    gap: 16px;
    padding: 0 16px;
  }

  .brand-name {
    display: none;
  }
}

@media (max-width: 640px) {
  .footer-content {
    grid-template-columns: 1fr;
    gap: 28px;
  }

  .site-footer {
    padding: 40px 0 24px;
  }
}
</style>
