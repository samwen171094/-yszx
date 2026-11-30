import { http } from './request'
import { downloadFile } from '@/utils/download'
import type { PageResult } from '@/types/api'
import type {
  StudentDetail,
  StudentInterviewRecord,
  StudentListItem
} from '@/types/student'

export interface StudentQuery {
  keyword?: string
  status?: number
  page: number
  pageSize: number
}

export function fetchStudents(params: StudentQuery) {
  return http.get<PageResult<StudentListItem>>('/students', { params })
}

export function updateStudentStatus(id: number, status: 0 | 1) {
  return http.put<void>(`/students/${id}/status`, { status })
}

export function batchStudentStatus(ids: number[], status: 0 | 1) {
  return http.put<void>('/students/batch-status', { ids, status })
}

export function deleteStudent(id: number) {
  return http.delete<void>(`/students/${id}`)
}

export function batchDeleteStudents(ids: number[]) {
  return http.delete<void>('/students/batch', { data: { ids } })
}

export function fetchStudentDetail(id: number) {
  return http.get<StudentDetail>(`/students/${id}/detail`)
}

export function fetchStudentInterviews(id: number, page: number, pageSize: number) {
  return http.get<PageResult<StudentInterviewRecord>>(`/students/${id}/interviews`, {
    params: { page, pageSize }
  })
}

/** 按筛选导出（A-U08，10 列）；文件名由服务端 RFC 5987 filename* 决定。 */
export function exportStudents(params: { keyword?: string; status?: number }) {
  return downloadFile('/students/export', params as Record<string, unknown>, 'students_export.xlsx')
}
