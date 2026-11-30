import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

const SUPER_ADMIN = 'super_admin'

/**
 * 权限码集合（04 §2.8）：由 GET /auth/profile 装载，控制菜单与按钮可见性。
 * 后端权限校验始终以服务端为准，前端仅做展示层收敛。
 */
export const usePermissionStore = defineStore('permission', () => {
  const roleCode = ref('')
  const permissions = ref<string[]>([])
  /** 本次会话是否已加载过 profile；刷新页面后由路由守卫重新拉取。 */
  const loaded = ref(false)

  const isSuperAdmin = computed(() => roleCode.value === SUPER_ADMIN)

  function setPermissions(nextRoleCode: string, nextPermissions: string[]) {
    roleCode.value = nextRoleCode
    permissions.value = [...nextPermissions]
    loaded.value = true
  }

  function hasPermission(code: string): boolean {
    return isSuperAdmin.value || permissions.value.includes(code)
  }

  function hasAnyPermission(codes: string[]): boolean {
    return isSuperAdmin.value || codes.some((code) => permissions.value.includes(code))
  }

  function clear() {
    roleCode.value = ''
    permissions.value = []
    loaded.value = false
  }

  return {
    roleCode,
    permissions,
    loaded,
    isSuperAdmin,
    setPermissions,
    hasPermission,
    hasAnyPermission,
    clear
  }
})
