export interface AdminLoginPayload {
  account: string
  password: string
}

export interface AdminTokenResponse {
  accessToken: string
  refreshToken: string
}

export interface AdminProfile {
  id: number
  account: string
  roleId: number | null
  roleName: string
  roleCode: string
  permissions: string[]
}
