import axios, { type AxiosRequestConfig, type AxiosResponse } from 'axios'
import { ElMessage } from 'element-plus'
import type { ApiResponse, FieldErrorItem, FileErrorItem } from '@/types/api'
import { useUserStore } from '@/store/user'

/**
 * 管理端请求封装：
 * - 自动携带后台 accessToken（与学员端 token 完全隔离）；
 * - 按 04 §2.3 解包统一响应；
 * - 401 清登录态并跳转 /admin/login；403 / 429 等给出可读提示。
 */
export class ApiError extends Error {
  readonly code: number
  readonly fieldErrors?: FieldErrorItem[]
  readonly fileErrors?: FileErrorItem[]

  constructor(
    code: number,
    message: string,
    fieldErrors?: FieldErrorItem[],
    fileErrors?: FileErrorItem[]
  ) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.fieldErrors = fieldErrors
    this.fileErrors = fileErrors
  }
}

const loginPath = `${import.meta.env.BASE_URL}login`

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
      throw new ApiError(
        body.code,
        body.message,
        body.fieldErrors ?? undefined,
        body.fileErrors ?? undefined
      )
    }
    // 拦截器解包后返回业务 data，http.* 的泛型即业务数据类型。
    return body.data as unknown as AxiosResponse
  },
  (error) => {
    if (axios.isCancel(error)) {
      return Promise.reject(error)
    }

    const response = error.response as AxiosResponse<ApiResponse<unknown>> | undefined
    const status = response?.status
    const body = response?.data
    const code = body?.code ?? status ?? -1
    const message = body?.message ?? statusMessage(status)

    if (status === 401) {
      useUserStore().clearSession()
      if (!window.location.pathname.endsWith('/login')) {
        window.location.assign(loginPath)
      }
    } else {
      ElMessage.error(message)
    }

    return Promise.reject(
      new ApiError(code, message, body?.fieldErrors ?? undefined, body?.fileErrors ?? undefined)
    )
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
    case 409:
      return '数据冲突，请刷新后重试'
    case 423:
      return '账号已被临时锁定'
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
