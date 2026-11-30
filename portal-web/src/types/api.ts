/**
 * 统一响应与分页类型（04.API接口设计 §2.3 / §2.4）。
 * 业务 DTO 类型后续由 `pnpm gen:types` 从后端 openapi.json 生成，不手工维护。
 */
export interface ApiResponse<T = unknown> {
  code: number
  message: string
  data: T
  fieldErrors?: FieldErrorItem[] | null
  fileErrors?: FileErrorItem[] | null
}

export interface FieldErrorItem {
  field: string
  reason: string
}

export interface FileErrorItem {
  row: number
  field: string
  reason: string
}

export interface PageResult<T> {
  list: T[]
  total: number
  page: number
  pageSize: number
}
