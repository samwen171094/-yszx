/**
 * 站点配置（04 §4.9 P-S01，公开接口）。
 * 用于导航栏 / 页脚品牌、浏览器标签标题与站点图标，兜底口径同 A-T01：
 * siteName 为空时前端回退内置常量「云枢智学」，其余字段可为 null。
 */
export interface SiteSetting {
  siteName: string
  siteDescription: string | null
  logoUrl: string | null
  defaultAvatar: string | null
}
