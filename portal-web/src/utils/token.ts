/**
 * 学员端令牌存储（记住我口径）：
 * 勾选「记住我」落 localStorage（关闭浏览器保持登录），不勾选落 sessionStorage（仅当前会话）。
 * 静默续期沿用当前存储位置，不在续期时改变记住我语义。
 */

export type TokenStorageKind = 'local' | 'session'

const TOKEN_KEY = 'yszx_portal_token'
const REFRESH_TOKEN_KEY = 'yszx_portal_refresh_token'
const STORAGE_KIND_KEY = 'yszx_portal_token_storage'

export interface StoredTokens {
  accessToken: string
  refreshToken: string
  remember: boolean
}

function pickStorage(kind: TokenStorageKind): Storage {
  return kind === 'local' ? localStorage : sessionStorage
}

export function saveTokens(accessToken: string, refreshToken: string, remember: boolean) {
  clearTokens()
  const kind: TokenStorageKind = remember ? 'local' : 'session'
  const storage = pickStorage(kind)
  storage.setItem(TOKEN_KEY, accessToken)
  storage.setItem(REFRESH_TOKEN_KEY, refreshToken)
  storage.setItem(STORAGE_KIND_KEY, kind)
}

export function readTokens(): StoredTokens | null {
  // 以写入时记录的存储位置为准，避免两端残留混淆
  const kind = (localStorage.getItem(STORAGE_KIND_KEY) ?? sessionStorage.getItem(STORAGE_KIND_KEY)) as
    | TokenStorageKind
    | null
  const storage = pickStorage(kind === 'session' ? 'session' : 'local')
  const accessToken = storage.getItem(TOKEN_KEY)
  const refreshToken = storage.getItem(REFRESH_TOKEN_KEY)
  if (!accessToken || !refreshToken) {
    return null
  }
  return { accessToken, refreshToken, remember: kind !== 'session' }
}

export function clearTokens() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(REFRESH_TOKEN_KEY)
  localStorage.removeItem(STORAGE_KIND_KEY)
  sessionStorage.removeItem(TOKEN_KEY)
  sessionStorage.removeItem(REFRESH_TOKEN_KEY)
  sessionStorage.removeItem(STORAGE_KIND_KEY)
}
