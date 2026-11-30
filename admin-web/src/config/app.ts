/**
 * 前端运行开关。
 *
 * authEnabled 用于认证模块接入前的开发期预览：
 * - 开发环境 .env.development 设置为 false，可免登录访问后台页面；
 * - 生产环境 .env.production 为 true，恢复正常登录守卫；
 * - 未配置时默认开启认证校验。
 */
export const authEnabled = import.meta.env.VITE_AUTH_ENABLED !== 'false'
