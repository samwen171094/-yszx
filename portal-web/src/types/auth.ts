/** 学员端认证与个人中心契约（04 §4.1 / §4.8）。 */

/** 短信验证码场景（P-A01） */
export type SmsCodeType = 'register' | 'login' | 'reset'

/** P-A01 响应 */
export interface SmsCodeResult {
  expireSeconds: number
  /** 验证码明文：仅 dev 环境返回，用于无短信通道时联调 */
  devCode: string | null
}

/** P-A02 / P-A03 / P-A04 / P-A07 响应 */
export interface TokenPair {
  accessToken: string
  refreshToken: string
}

/** P-M01 响应 */
export interface PortalProfile {
  id: number
  nickname: string
  /** 脱敏手机号 138****1234（只读展示） */
  mobile: string
  email: string | null
  /** 0 保密 / 1 男 / 2 女 */
  gender: number
  preferredSubjectId: number | null
  avatar: string | null
  guideFinished: boolean
  stats: {
    practiceCount: number
    interviewCount: number
    wrongQuestionCount: number
  }
  study: {
    totalDays: number
    /** 整数百分比 */
    accuracyRate: number
  }
}

/** P-M02 入参 */
export interface ProfileUpdatePayload {
  nickname: string
  email?: string | null
  gender?: number
  preferredSubjectId?: number | null
  avatar?: string | null
}

/** P-M05 响应 */
export interface AvatarUploadResult {
  url: string
}
