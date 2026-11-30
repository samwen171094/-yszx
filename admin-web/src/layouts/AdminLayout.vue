<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { logoutAdmin } from '@/api/auth'
import { authEnabled } from '@/config/app'
import { adminMenu } from '@/config/menu'
import { useUserStore } from '@/store/user'
import { usePermissionStore } from '@/store/permission'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()
const collapsed = ref(false)
const loggingOut = ref(false)

const portalUrl = import.meta.env.VITE_PORTAL_URL || '/'

const breadcrumb = computed(() => {
  const title = String(route.meta.title ?? '')
  const group = route.meta.group as string | undefined
  return group ? [group, title] : [title]
})

/** 菜单按权限码过滤；开发期关闭认证时展示全部菜单。 */
const visibleMenu = computed(() =>
  adminMenu
    .map((group) => ({
      ...group,
      items: group.items.filter((item) => {
        if (!authEnabled) return true
        if (item.superAdminOnly) return permissionStore.isSuperAdmin
        return !item.permission || permissionStore.hasPermission(item.permission)
      })
    }))
    .filter((group) => group.items.length > 0)
)

function openPortal() {
  window.open(portalUrl, '_blank', 'noopener,noreferrer')
}

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }

  loggingOut.value = true
  try {
    await logoutAdmin(userStore.refreshToken)
  } catch {
    // 登出接口幂等；即使网络失败也清理本地登录态
  } finally {
    userStore.clearSession()
    permissionStore.clear()
    loggingOut.value = false
    router.replace('/login')
  }
}
</script>

<template>
  <div class="admin-shell">
    <aside class="admin-sidebar" :class="{ 'is-collapsed': collapsed }">
      <div class="sidebar-header">
        <router-link to="/dashboard" class="brand">
          <span class="brand-mark" aria-hidden="true"></span>
          <span v-show="!collapsed" class="brand-name">云枢智学后台</span>
        </router-link>
      </div>

      <el-scrollbar class="sidebar-scroll">
        <el-menu
          :default-active="route.path"
          :collapse="collapsed"
          :collapse-transition="false"
          router
          class="admin-menu"
        >
          <div v-for="group in visibleMenu" :key="group.title" class="nav-group">
            <div v-show="!collapsed" class="nav-group-title">{{ group.title }}</div>
            <el-menu-item v-for="item in group.items" :key="item.path" :index="item.path">
              <el-icon><component :is="item.icon" /></el-icon>
              <template #title>{{ item.title }}</template>
            </el-menu-item>
          </div>
        </el-menu>
      </el-scrollbar>

      <div class="sidebar-footer">
        <el-button text class="back-link" @click="openPortal">
          <el-icon><HomeFilled /></el-icon>
          <span v-show="!collapsed">返回前台</span>
        </el-button>
      </div>
    </aside>

    <div class="admin-main">
      <header class="admin-header">
        <div class="header-left">
          <el-button text class="icon-button" @click="collapsed = !collapsed">
            <el-icon :size="18">
              <Expand v-if="collapsed" />
              <Fold v-else />
            </el-icon>
          </el-button>

          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">管理后台</el-breadcrumb-item>
            <el-breadcrumb-item v-for="item in breadcrumb" :key="item">
              {{ item }}
            </el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-right">
          <el-tag v-if="!authEnabled" type="info" effect="plain" round>未登录预览</el-tag>

          <el-tooltip content="暂无新通知" placement="bottom">
            <el-button text circle class="icon-button">
              <el-icon :size="18"><Bell /></el-icon>
            </el-button>
          </el-tooltip>

          <el-tag v-if="permissionStore.isSuperAdmin" type="warning" effect="plain" round>
            超级管理员
          </el-tag>

          <el-dropdown trigger="click">
            <span class="user-entry">
              <el-avatar :size="30">
                {{ (userStore.user?.nickname || userStore.user?.username || '管').slice(0, 1) }}
              </el-avatar>
              <span class="user-name">
                {{ userStore.user?.nickname || userStore.user?.username || '管理员' }}
              </span>
              <el-icon :size="12"><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item @click="openPortal">
                  <el-icon><HomeFilled /></el-icon> 返回前台
                </el-dropdown-item>
                <el-dropdown-item @click="router.push('/system/settings')">
                  <el-icon><Setting /></el-icon> 系统设置
                </el-dropdown-item>
                <el-dropdown-item divided :disabled="loggingOut" @click="handleLogout">
                  <el-icon><SwitchButton /></el-icon> 退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="admin-content">
        <router-view v-slot="{ Component }">
          <transition name="page-fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>
</template>

<style scoped lang="scss">
.admin-shell {
  display: flex;
  min-height: 100vh;
  background: var(--bg-color);
}

/* ---------- 侧边栏 ---------- */
.admin-sidebar {
  width: 240px;
  flex: none;
  height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--bg-dark);
  color: #fff;
  transition: width 0.2s ease;

  &.is-collapsed {
    width: 64px;
  }
}

.sidebar-header {
  display: flex;
  align-items: center;
  height: 64px;
  padding: 0 20px;
  flex: none;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  color: #fff;
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 1px;
  white-space: nowrap;
}

.brand-mark {
  font-size: 24px;
}

.brand-name {
  overflow: hidden;
}

.is-collapsed .sidebar-header {
  justify-content: center;
  padding: 0;
}

.sidebar-scroll {
  flex: 1;
  min-height: 0;
}

.sidebar-scroll :deep(.el-scrollbar__view) {
  padding: 8px 10px 16px;
}

.admin-menu {
  border-right: none;
  background: transparent;
  --el-menu-bg-color: transparent;
  --el-menu-text-color: rgba(255, 255, 255, 0.72);
  --el-menu-hover-bg-color: rgba(255, 255, 255, 0.08);
  --el-menu-active-color: #fff;
}

.nav-group {
  margin-bottom: 8px;
}

.nav-group-title {
  padding: 14px 14px 6px;
  color: rgba(255, 255, 255, 0.38);
  font-size: 11px;
  letter-spacing: 1px;
}

.admin-menu :deep(.el-menu-item) {
  height: 44px;
  line-height: 44px;
  margin: 4px 0;
  border-radius: 8px;

  .el-icon {
    font-size: 18px;
  }

  &:hover {
    color: #fff;
  }

  &.is-active {
    background: var(--brand-mark-gradient);
    color: #fff;
    font-weight: 600;
  }
}

.is-collapsed .admin-menu :deep(.el-menu-item) {
  justify-content: center;
  padding: 0;
  margin: 4px 0;
}

.sidebar-footer {
  flex: none;
  padding: 10px;
  border-top: 1px solid rgba(255, 255, 255, 0.08);
}

.back-link {
  width: 100%;
  justify-content: flex-start;
  gap: 8px;
  color: rgba(255, 255, 255, 0.7);

  &:hover {
    color: #fff;
    background: rgba(255, 255, 255, 0.08);
  }
}

.is-collapsed .back-link {
  justify-content: center;
  padding: 8px 0;
}

/* ---------- 主区域 ---------- */
.admin-main {
  flex: 1;
  min-width: 0;
  height: 100vh;
  display: flex;
  flex-direction: column;
}

.admin-header {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 64px;
  padding: 0 24px;
  background: #fff;
  border-bottom: 1px solid var(--border-light);
}

.header-left,
.header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.icon-button {
  padding: 7px;
}

.user-entry {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: var(--text-regular);
}

.user-name {
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
}

.admin-content {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 20px 24px 24px;
}

.page-fade-enter-active,
.page-fade-leave-active {
  transition: opacity 0.15s ease, transform 0.15s ease;
}

.page-fade-enter-from {
  opacity: 0;
  transform: translateY(4px);
}

.page-fade-leave-to {
  opacity: 0;
}
</style>
