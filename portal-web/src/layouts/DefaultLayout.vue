<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

const navItems = [
  { label: '首页', to: '/' },
  { label: '题库中心', to: '/questions' },
  { label: '刷题练习', to: '/practice' },
  { label: '错题本', to: '/wrong-book' },
  { label: '学习路线', to: '/routes' },
  { label: 'AI 面试', to: '/interview' }
]

function handleLogout() {
  userStore.clearSession()
  router.push('/')
}
</script>

<template>
  <div class="portal-shell">
    <header class="site-header">
      <router-link to="/" class="brand">
        <span class="brand-mark" aria-hidden="true"></span>
        <span class="brand-name">云枢智学</span>
      </router-link>

      <nav class="site-nav">
        <router-link
          v-for="item in navItems"
          :key="item.to"
          :to="item.to"
          class="nav-link"
          active-class="is-active"
        >
          {{ item.label }}
        </router-link>
      </nav>

      <div class="header-actions">
        <template v-if="userStore.isLoggedIn">
          <el-dropdown trigger="click">
            <span class="user-entry">
              <el-avatar :size="30" :src="userStore.user?.avatar || undefined">
                {{ userStore.user?.nickname?.slice(0, 1) || '学' }}
              </el-avatar>
              <span class="user-name">{{ userStore.user?.nickname || '学员' }}</span>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item @click="router.push('/profile')">个人中心</el-dropdown-item>
                <el-dropdown-item divided @click="handleLogout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
        <template v-else>
          <router-link to="/login" class="login-link">登录</router-link>
          <el-button type="primary" round @click="router.push('/login')">开始学习</el-button>
        </template>
      </div>
    </header>

    <main class="site-main">
      <router-view />
    </main>

    <footer class="site-footer">
      <span class="brand-mark" aria-hidden="true"></span>
      <span>云枢智学 · AI 驱动的学习与面试训练平台</span>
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

.site-header {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  align-items: center;
  gap: 32px;
  height: 64px;
  padding: 0 40px;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid var(--border-light);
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

.brand-mark {
  font-size: 26px;
}

.site-nav {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
  min-width: 0;
  overflow-x: auto;
}

.nav-link {
  padding: 8px 14px;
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
  gap: 12px;
  white-space: nowrap;
}

.login-link {
  color: var(--text-regular);
}

.user-entry {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: var(--text-regular);
}

.user-name {
  max-width: 96px;
  overflow: hidden;
  text-overflow: ellipsis;
}

.site-main {
  flex: 1;
  width: 100%;
}

.site-footer {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 72px;
  color: var(--text-secondary);
  font-size: 13px;
  border-top: 1px solid var(--border-light);
  background: var(--bg-white);
}

.site-footer .brand-mark {
  font-size: 16px;
}

@media (max-width: 900px) {
  .site-header {
    padding: 0 16px;
    gap: 16px;
  }

  .site-nav {
    display: none;
  }
}
</style>
