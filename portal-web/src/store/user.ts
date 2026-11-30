import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

const TOKEN_KEY = 'yszx_portal_token'
const REFRESH_TOKEN_KEY = 'yszx_portal_refresh_token'
const USER_KEY = 'yszx_portal_user'

export interface PortalUser {
  id: number
  nickname: string
  mobile?: string
  avatar?: string
}

/**
 * 学员端登录态（02 §3.3）：token 存 localStorage，请求头携带；
 * 与后台管理端 token 完全隔离，互不通用。
 */
export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) ?? '')
  const refreshToken = ref(localStorage.getItem(REFRESH_TOKEN_KEY) ?? '')
  const user = ref<PortalUser | null>(readUser())

  const isLoggedIn = computed(() => Boolean(token.value))

  function setSession(accessToken: string, nextRefreshToken: string, profile?: PortalUser) {
    token.value = accessToken
    refreshToken.value = nextRefreshToken
    localStorage.setItem(TOKEN_KEY, accessToken)
    localStorage.setItem(REFRESH_TOKEN_KEY, nextRefreshToken)
    if (profile) {
      setUser(profile)
    }
  }

  function setUser(profile: PortalUser) {
    user.value = profile
    localStorage.setItem(USER_KEY, JSON.stringify(profile))
  }

  function clearSession() {
    token.value = ''
    refreshToken.value = ''
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(REFRESH_TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }

  return { token, refreshToken, user, isLoggedIn, setSession, setUser, clearSession }
})

function readUser(): PortalUser | null {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) return null
  try {
    return JSON.parse(raw) as PortalUser
  } catch {
    localStorage.removeItem(USER_KEY)
    return null
  }
}
