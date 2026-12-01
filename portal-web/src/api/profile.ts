import { http } from './request'
import type { AvatarUploadResult, PortalProfile, ProfileUpdatePayload } from '@/types/auth'

/** P-M01 个人信息（手机号为脱敏展示值） */
export function getProfile(silent = false) {
  return http.get<PortalProfile>('/profile', silent ? { silentError: true } : undefined)
}

/** P-M02 修改资料（邮箱留空按清空处理；头像须为站内 /files 直链） */
export function updateProfile(payload: ProfileUpdatePayload) {
  return http.put<void>('/profile', payload)
}

/** P-M05 上传头像（前端已裁剪为 200×200；服务端软校验 JPG/PNG、≤5MB、≤1024×1024） */
export function uploadAvatar(file: Blob, filename: string) {
  const formData = new FormData()
  formData.append('file', new File([file], filename, { type: file.type }))
  return http.post<AvatarUploadResult>('/files/avatar', formData)
}
