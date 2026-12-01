<script setup lang="ts">
import { onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useSiteStore } from '@/store/site'
import { useUserStore } from '@/store/user'

const route = useRoute()
const siteStore = useSiteStore()
const userStore = useUserStore()

/** 浏览器标签标题统一为「{页面标题} - {平台名称}」（04 §5 A-T01 口径，D4-23） */
function applyDocumentTitle() {
  const title = route.meta.title ? `${route.meta.title} - ${siteStore.siteName}` : siteStore.siteName
  document.title = title
}

onMounted(() => {
  // 站点配置驱动品牌 / 标题 / favicon；接口未就绪时 store 内置兜底
  void siteStore.loadSiteSetting()
  applyDocumentTitle()
  // 已登录时静默拉取个人资料，供导航栏展示昵称/头像
  if (userStore.isLoggedIn) {
    void userStore.loadProfile(true).catch(() => {})
  }
})

watch(() => route.meta.title, applyDocumentTitle)
watch(() => siteStore.siteName, applyDocumentTitle)
</script>

<template>
  <router-view />
</template>
