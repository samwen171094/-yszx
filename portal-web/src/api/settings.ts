import { http } from './request'
import type { SiteSetting } from '@/types/site'

/**
 * P-S01 站点配置（公开，04 §4.9）。
 * 导航栏 / 页脚 / 浏览器标题 / favicon 的平台名称与 Logo 来源（D4-23）。
 * 公开接口：401 不跳登录、失败不弹提示，由 store/site 兜底为内置「云枢智学」
 * （后端过滤链尚未放行本接口前会 401，不能当作登录失效处理）。
 */
export function getSiteSetting() {
  return http.get<SiteSetting>('/settings', { skipAuthRedirect: true, silentError: true })
}
