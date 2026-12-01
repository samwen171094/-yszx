/// <reference types="vite/client" />

declare module '*.vue' {
  import type { DefineComponent } from 'vue'
  const component: DefineComponent<Record<string, never>, Record<string, never>, unknown>
  export default component
}

interface ImportMetaEnv {
  readonly VITE_API_BASE_URL: string
  /** 管理后台入口前缀（页脚 / 用户下拉「管理后台」跳管理端登录页） */
  readonly VITE_ADMIN_BASE_URL: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
