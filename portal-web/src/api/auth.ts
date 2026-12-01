import { http } from './request'
import type { SmsCodeResult, SmsCodeType, TokenPair } from '@/types/auth'

/** P-A01 发送短信验证码（公开；dev 环境响应带 devCode 明文） */
export function sendSmsCode(mobile: string, type: SmsCodeType) {
  return http.post<SmsCodeResult>('/auth/sms-code', { mobile, type })
}

/** P-A02 注册（公开；成功即签发双令牌） */
export function register(mobile: string, code: string, password: string) {
  return http.post<TokenPair>('/auth/register', { mobile, code, password })
}

/** P-A03 密码登录（公开；account 为手机号或邮箱） */
export function loginByPassword(account: string, password: string) {
  return http.post<TokenPair>('/auth/login/password', { account, password })
}

/** P-A04 验证码登录（公开） */
export function loginBySms(mobile: string, code: string) {
  return http.post<TokenPair>('/auth/login/sms', { mobile, code })
}

/**
 * P-A07 刷新令牌（轮换签发）。
 * 静默续期专用：不弹提示、不触发 401 跳转与二次续期，由调用方处理失败。
 */
export function refreshTokens(refreshToken: string) {
  return http.post<TokenPair>(
    '/auth/refresh',
    null,
    { headers: { 'X-Refresh-Token': refreshToken }, silentError: true, skipAuthRedirect: true, skipAuthRefresh: true }
  )
}

/** P-A08 登出（幂等；携带 X-Refresh-Token） */
export function logout(refreshToken: string | null) {
  return http.post<void>(
    '/auth/logout',
    null,
    {
      headers: refreshToken ? { 'X-Refresh-Token': refreshToken } : undefined,
      silentError: true,
      skipAuthRedirect: true,
      skipAuthRefresh: true
    }
  )
}
