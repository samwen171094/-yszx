import axios, { type AxiosRequestConfig, type AxiosResponse } from 'axios'
import { ElMessage } from 'element-plus'
import type { ApiResponse, FieldErrorItem } from '@/types/api'
import { useUserStore } from '@/store/user'

declare module 'axios' {
  export interface AxiosRequestConfig {
    /** 请求失败时不弹全局错误提示（调用方自行降级，如演示数据回退） */
    silentError?: boolean
    /** 401 时不清理登录态、不跳转登录页（公开接口用：后端未放行时不应视为登录失效） */
    skipAuthRedirect?: boolean
    /** 401 时不尝试静默续期（刷新/登出接口自身用，避免递归） */
    skipAuthRefresh?: boolean
    /** 内部标记：静默续期后已重放过一次 */
    _retried?: boolean
  }
}

/**
 * 统一请求封装：
 * - 自动携带学员端 accessToken；
 * - 按 04 §2.3 解包 { code, message, data }，业务码非 0 视为失败；
 * - 401 优先静默续期（P-A07）并重放原请求，续期失败才清登录态跳登录页
 *   （公开接口可经 skipAuthRedirect 关闭跳转）；参数校验错误展示首个字段原因。
 */
export class ApiError extends Error {
  readonly code: number
  readonly fieldErrors?: FieldErrorItem[]

  constructor(code: number, message: string, fieldErrors?: FieldErrorItem[]) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.fieldErrors = fieldErrors
  }
}

const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  timeout: 15000
})

service.interceptors.request.use((config) => {
  const userStore = useUserStore()
  if (userStore.token) {
    config.headers.Authorization = `Bearer ${userStore.token}`
  }
  return config
})

service.interceptors.response.use(
  (response: AxiosResponse) => {
    if (response.config.responseType === 'blob') {
      return response
    }
    const body = response.data as ApiResponse<unknown>
    if (body.code !== 0) {
      throw new ApiError(body.code, body.message, body.fieldErrors ?? undefined)
    }
    // 拦截器解包后返回业务 data，http.* 的泛型即业务数据类型。
    return body.data as unknown as AxiosResponse
  },
  async (error) => {
    if (axios.isCancel(error)) {
      return Promise.reject(error)
    }

    const response = error.response as AxiosResponse<ApiResponse<unknown>> | undefined
    const status = response?.status
    const body = response?.data
    const code = body?.code ?? status ?? -1
    const message = body?.message ?? statusMessage(status)
    const config = error.config as (AxiosRequestConfig & { _retried?: boolean }) | undefined

    // 401 优先静默续期一次并重放原请求（P-A07，单飞逻辑在 user store）
    if (status === 401 && config && !config.skipAuthRedirect && !config.skipAuthRefresh && !config._retried) {
      const newToken = await useUserStore().tryRefreshAccessToken()
      if (newToken) {
        config._retried = true
        config.headers = {
          ...(config.headers as Record<string, string> | undefined),
          Authorization: `Bearer ${newToken}`
        }
        return service.request(config)
      }
    }

    if (status === 401 && !config?.skipAuthRedirect) {
      useUserStore().clearSession()
      const redirect = encodeURIComponent(`${window.location.pathname}${window.location.search}`)
      if (!window.location.pathname.endsWith('/login')) {
        window.location.assign(`/login?redirect=${redirect}`)
      }
    } else if (!config?.silentError) {
      ElMessage.error(message)
    }

    return Promise.reject(new ApiError(code, message, body?.fieldErrors ?? undefined))
  }
)

function statusMessage(status?: number): string {
  switch (status) {
    case 400:
      return '请求参数有误'
    case 403:
      return '没有操作权限'
    case 404:
      return '请求的资源不存在'
    case 429:
      return '操作过于频繁，请稍后再试'
    case 503:
      return '服务暂时不可用'
    default:
      return '网络异常，请稍后重试'
  }
}

/** 已解包的业务数据请求（拦截器直接返回 data）。 */
export const http = {
  get<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
    return service.get(url, config) as unknown as Promise<T>
  },
  post<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
    return service.post(url, data, config) as unknown as Promise<T>
  },
  put<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
    return service.put(url, data, config) as unknown as Promise<T>
  },
  patch<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
    return service.patch(url, data, config) as unknown as Promise<T>
  },
  delete<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
    return service.delete(url, config) as unknown as Promise<T>
  }
}

export default service
