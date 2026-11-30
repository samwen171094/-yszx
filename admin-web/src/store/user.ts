import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import type { AdminProfile } from '@/types/auth'

const TOKEN_KEY = 'yszx_admin_token'
const REFRESH_TOKEN_KEY = 'yszx_admin_refresh_token'
const USER_KEY = 'yszx_admin_user'

export interface AdminUser {
  id: number
  username: string
  nickname?: string
  roleCode?: string
  roleName?: string
}

/**
 * 管理端登录态（02 §2.5 / D12）：与学员端 token 完全隔离。
 */
export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) ?? '')
  const refreshToken = ref(localStorage.getItem(REFRESH_TOKEN_KEY) ?? '')
  const user = ref<AdminUser | null>(readUser())

  const isLoggedIn = computed(() => Boolean(token.value))

  function setSession(accessToken: string, nextRefreshToken: string, profile?: AdminUser) {
    token.value = accessToken
    refreshToken.value = nextRefreshToken
    localStorage.setItem(TOKEN_KEY, accessToken)
    localStorage.setItem(REFRESH_TOKEN_KEY, nextRefreshToken)
    if (profile) {
      setUser(profile)
    }
  }

  function setUser(profile: AdminUser) {
    user.value = profile
    localStorage.setItem(USER_KEY, JSON.stringify(profile))
  }

  /** 用 /auth/profile 结果回填用户信息（刷新时由路由守卫调用）。 */
  function applyProfile(profile: AdminProfile) {
    setUser({
      id: profile.id,
      username: profile.account,
      nickname: profile.account,
      roleCode: profile.roleCode,
      roleName: profile.roleName
    })
  }

  function clearSession() {
    token.value = ''
    refreshToken.value = ''
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(REFRESH_TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }

  return { token, refreshToken, user, isLoggedIn, setSession, setUser, applyProfile, clearSession }
})

function readUser(): AdminUser | null {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as AdminUser
  } catch {
    localStorage.removeItem(USER_KEY)
    return null
  }
}
