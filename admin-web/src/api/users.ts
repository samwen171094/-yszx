import { http } from './request'
import type { PageResult } from '@/types/api'
import type {
  AdminUserDetail,
  AdminUserItem,
  BatchIdsPayload,
  BatchStatusPayload,
  ResetPasswordResult,
  RoleOption,
  UserCreatePayload,
  UserUpdatePayload
} from '@/types/system'

export interface UserQuery {
  keyword?: string
  roleId?: number
  status?: number
  page: number
  pageSize: number
}

export function fetchUsers(params: UserQuery) {
  return http.get<PageResult<AdminUserItem>>('/users', { params })
}

export function createUser(payload: UserCreatePayload) {
  return http.post<void>('/users', payload)
}

export function updateUser(id: number, payload: UserUpdatePayload) {
  return http.put<void>(`/users/${id}`, payload)
}

export function batchUpdateUserStatus(payload: BatchStatusPayload) {
  return http.put<void>('/users/batch-status', payload)
}

export function deleteUser(id: number) {
  return http.delete<void>(`/users/${id}`)
}

export function batchDeleteUsers(payload: BatchIdsPayload) {
  return http.delete<void>('/users/batch', { data: payload })
}

export function resetUserPassword(id: number) {
  return http.post<ResetPasswordResult>(`/users/${id}/reset-password`)
}

export function fetchUserDetail(id: number) {
  return http.get<AdminUserDetail>(`/users/${id}/detail`)
}

export function fetchRoleOptions() {
  return http.get<RoleOption[]>('/users/role-options')
}
