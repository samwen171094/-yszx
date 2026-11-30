import { http } from './request'
import { downloadFile } from '@/utils/download'
import type { PageResult } from '@/types/api'
import type {
  CourseImportConfirmResult,
  CourseImportPreview,
  CourseItem,
  CoursePayload,
  CourseStats
} from '@/types/content'

export interface CourseQuery {
  keyword?: string
  subjectId?: number
  source?: number
  page: number
  pageSize: number
}

export function fetchCourseStats() {
  return http.get<CourseStats>('/courses/stats')
}

export function fetchCourses(params: CourseQuery) {
  return http.get<PageResult<CourseItem>>('/courses', { params })
}

export function createCourse(payload: CoursePayload) {
  return http.post<void>('/courses', payload)
}

export function updateCourse(id: number, payload: CoursePayload) {
  return http.put<void>(`/courses/${id}`, payload)
}

export function deleteCourse(id: number) {
  return http.delete<void>(`/courses/${id}`)
}

export function previewCourseImport(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<CourseImportPreview>('/courses/import/preview', formData)
}

export function confirmCourseImport(token: string) {
  return http.post<CourseImportConfirmResult>('/courses/import/confirm', { token })
}

export function downloadCourseTemplate() {
  return downloadFile('/courses/import/template', {}, 'course_import_template.xlsx')
}
