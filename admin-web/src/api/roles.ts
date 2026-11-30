import { http } from './request'
import type { PermissionGroup, RoleCreatePayload, RoleItem } from '@/types/system'

export function fetchRoles() {
  return http.get<RoleItem[]>('/roles')
}

export function createRole(payload: RoleCreatePayload) {
  return http.post<void>('/roles', payload)
}

export function deleteRole(id: number) {
  return http.delete<void>(`/roles/${id}`)
}

export function fetchPermissionTree(roleId?: number) {
  return http.get<PermissionGroup[]>('/permissions/tree', {
    params: roleId ? { roleId } : undefined
  })
}

export function saveRolePermissions(id: number, permissionIds: number[]) {
  return http.put<void>(`/roles/${id}/permissions`, { permissionIds })
}
