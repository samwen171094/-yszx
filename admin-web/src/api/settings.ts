import { http } from './request'
import type { ImageUploadResult, SiteSettings, SiteSettingsPayload } from '@/types/system'

export function fetchSettings() {
  return http.get<SiteSettings>('/settings')
}

export function saveSettings(payload: SiteSettingsPayload) {
  return http.put<SiteSettings>('/settings', payload)
}

export function resetSettings() {
  return http.post<SiteSettings>('/settings/reset')
}

export function uploadImage(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<ImageUploadResult>('/files/image', formData)
}
