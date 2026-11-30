import { http } from './request'
import type { AdminLoginPayload, AdminProfile, AdminTokenResponse } from '@/types/auth'

const REFRESH_HEADER = 'X-Refresh-Token'

/** A-A01 后台登录 */
export function loginAdmin(payload: AdminLoginPayload) {
  return http.post<AdminTokenResponse>('/auth/login', payload)
}

/** A-A02 刷新令牌（旧 refreshToken 立即失效） */
export function refreshAdminToken(refreshToken: string) {
  return http.post<AdminTokenResponse>('/auth/refresh', undefined, {
    headers: { [REFRESH_HEADER]: refreshToken }
  })
}

/** A-A03 登出（幂等） */
export function logoutAdmin(refreshToken: string) {
  return http.post<void>('/auth/logout', undefined, {
    headers: { [REFRESH_HEADER]: refreshToken }
  })
}

/** A-A04 当前管理员信息与权限码 */
export function getAdminProfile() {
  return http.get<AdminProfile>('/auth/profile')
}
