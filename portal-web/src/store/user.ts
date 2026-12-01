import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { refreshTokens } from '@/api/auth'
import { getProfile } from '@/api/profile'
import type { PortalProfile, TokenPair } from '@/types/auth'
import { clearTokens, readTokens, saveTokens } from '@/utils/token'

/**
 * 学员端登录态单一来源（02 §3.3）：令牌 + 个人资料（profile），
 * 导航栏等展示字段由 userInfo 派生。与管理端 token 完全隔离，互不通用。
 */
export const useUserStore = defineStore('user', () => {
  const initial = readTokens()
  const token = ref(initial?.accessToken ?? '')
  const refreshToken = ref(initial?.refreshToken ?? '')
  const remember = ref(initial?.remember ?? true)
  const profile = ref<PortalProfile | null>(null)

  const isLoggedIn = computed(() => Boolean(token.value))
  /** 本期不支持后台账号登录学员端（用户已确认），学员均为普通学员；保留判定供后续扩展 */
  const isAdmin = computed(() => false)
  /** 导航栏 / 个人中心展示用的派生用户信息 */
  const userInfo = computed(() =>
    profile.value
      ? {
          id: profile.value.id,
          nickname: profile.value.nickname,
          avatar: profile.value.avatar,
          role: 'student' as const
        }
      : null
  )

  /** 登录 / 注册成功后写入双令牌（记住我：勾选 localStorage、不勾选 sessionStorage） */
  function setSession(pair: TokenPair, rememberLogin: boolean) {
    token.value = pair.accessToken
    refreshToken.value = pair.refreshToken
    remember.value = rememberLogin
    saveTokens(pair.accessToken, pair.refreshToken, rememberLogin)
  }

  function setProfile(next: PortalProfile) {
    profile.value = next
  }

  /** 拉取个人资料（P-M01），作为 profile 的唯一写入口 */
  async function loadProfile(silent = false) {
    profile.value = await getProfile(silent)
  }

  function clearSession() {
    token.value = ''
    refreshToken.value = ''
    profile.value = null
    clearTokens()
  }

  let refreshTask: Promise<string | null> | null = null

  /**
   * 静默续期（P-A07）：单飞（并发请求共享一次刷新），成功返回新 accessToken，
   * 失败清空登录态并返回 null。续期沿用当前存储位置（记住我语义不变）。
   */
  function tryRefreshAccessToken(): Promise<string | null> {
    if (!refreshToken.value) {
      return Promise.resolve(null)
    }
    refreshTask ??= (async () => {
      try {
        const pair = await refreshTokens(refreshToken.value)
        setSession(pair, remember.value)
        return pair.accessToken
      } catch {
        clearSession()
        return null
      } finally {
        refreshTask = null
      }
    })()
    return refreshTask
  }

  return {
    token,
    refreshToken,
    profile,
    isLoggedIn,
    isAdmin,
    userInfo,
    setSession,
    setProfile,
    loadProfile,
    clearSession,
    tryRefreshAccessToken
  }
})
