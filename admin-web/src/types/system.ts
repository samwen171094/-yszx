export interface RoleOption {
  id: number
  name: string
  code: string
}

export interface AdminUserItem {
  id: number
  username: string
  mobile: string
  email: string | null
  roleId: number
  roleName: string | null
  roleCode: string | null
  status: number
  isBuiltin: number
  avatarUrl: string | null
  lastLoginAt: string | null
  createdAt: string
}

export interface OperationLogBrief {
  id: number
  action: string
  targetType: string
  targetName: string
  createdAt: string
}

export interface AdminUserDetail {
  id: number
  username: string
  avatarUrl: string | null
  mobile: string
  email: string | null
  roleId: number
  roleName: string | null
  roleCode: string | null
  status: number
  isBuiltin: number
  createdAt: string
  lastLoginAt: string | null
  recentOperations: OperationLogBrief[]
}

export interface UserCreatePayload {
  username: string
  mobile: string
  email?: string | null
  roleId: number
  password: string
  status: number
}

export interface UserUpdatePayload {
  username: string
  mobile: string
  email?: string | null
  roleId: number
  newPassword?: string
  status: number
}

export interface BatchStatusPayload {
  ids: number[]
  status: number
}

export interface BatchIdsPayload {
  ids: number[]
}

export interface ResetPasswordResult {
  defaultPassword: string
}

export interface RoleItem {
  id: number
  name: string
  code: string
  description: string | null
  userCount: number
  isSuperAdmin: boolean
  permissions: string[]
}

export interface RoleCreatePayload {
  name: string
  code: string
  description?: string | null
}

export interface PermissionNode {
  id: number
  name: string
  code: string
  checked: boolean
}

export interface PermissionGroup {
  id: number
  name: string
  code: string
  permissions: PermissionNode[]
}

export interface OperationLogItem {
  id: number
  userId: number
  username: string
  action: string
  targetType: string
  targetName: string
  ip: string
  createdAt: string
}

export interface LogQueryParams {
  keyword?: string
  operationType?: string
  startDate?: string
  endDate?: string
  page?: number
  pageSize?: number
}

export interface SiteSettings {
  siteName: string
  siteDescription: string | null
  logoUrl: string | null
  defaultAvatar: string | null
}

export interface SiteSettingsPayload {
  siteName: string
  siteDescription?: string | null
  logoUrl?: string | null
  defaultAvatar?: string | null
}

export interface ImageUploadResult {
  url: string
}
