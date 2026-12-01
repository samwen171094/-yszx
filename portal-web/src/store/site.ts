import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { getSiteSetting } from '@/api/settings'

/** 内置兜底品牌名（P-S01 兜底口径同 A-T01：siteName 为空回填常量）。 */
const FALLBACK_SITE_NAME = '云枢智学'
const FALLBACK_SITE_DESCRIPTION = 'AI赋能的智能面试训练平台，助力每一位开发者拿到心仪的Offer。'

/**
 * 站点配置单一来源（D4-23）：
 * 导航栏 / 页脚 / 浏览器标签标题 / favicon 的平台名称与 Logo 统一从这里取。
 * 接口未就绪或返回空值时回退内置品牌；Logo 加载失败时由页面回退内置 .brand-mark 标识。
 */
export const useSiteStore = defineStore('site', () => {
  const siteName = ref(FALLBACK_SITE_NAME)
  const siteDescription = ref(FALLBACK_SITE_DESCRIPTION)
  const logoUrl = ref<string | null>(null)
  const defaultAvatar = ref<string | null>(null)
  /** Logo 请求或图片加载失败后置位，页面据此渲染内置标识 */
  const logoFailed = ref(false)

  const displayLogoUrl = computed(() => (logoFailed.value ? null : logoUrl.value))

  async function loadSiteSetting() {
    try {
      const setting = await getSiteSetting()
      siteName.value = setting.siteName?.trim() || FALLBACK_SITE_NAME
      siteDescription.value = setting.siteDescription?.trim() || FALLBACK_SITE_DESCRIPTION
      logoUrl.value = setting.logoUrl?.trim() || null
      defaultAvatar.value = setting.defaultAvatar?.trim() || null
      logoFailed.value = false
      applyFavicon()
    } catch {
      // 站点配置接口未就绪：保持内置品牌，不影响页面渲染
    }
  }

  function onLogoError() {
    logoFailed.value = true
    applyFavicon()
  }

  /** favicon 跟随站点 Logo；未配置或加载失败时保留 index.html 内置图标 */
  function applyFavicon() {
    const link = document.querySelector<HTMLLinkElement>("link[rel='icon']")
    if (!link) return
    if (link.dataset.defaultHref === undefined) {
      link.dataset.defaultHref = link.href
    }
    link.href = displayLogoUrl.value || link.dataset.defaultHref
  }

  return {
    siteName,
    siteDescription,
    logoUrl,
    defaultAvatar,
    displayLogoUrl,
    loadSiteSetting,
    onLogoError
  }
})
