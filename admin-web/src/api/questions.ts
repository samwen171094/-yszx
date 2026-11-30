import { http } from './request'
import { downloadFile } from '@/utils/download'
import type { PageResult } from '@/types/api'
import type {
  QuestionDetail,
  QuestionImportConfirmResult,
  QuestionImportPreview,
  QuestionItem,
  QuestionPayload,
  QuestionStats
} from '@/types/content'

export interface QuestionQuery {
  keyword?: string
  subjectId?: number
  stageId?: number
  type?: number
  difficulty?: number
  status?: number
  page: number
  pageSize: number
}

export function fetchQuestionStats() {
  return http.get<QuestionStats>('/questions/stats')
}

export function fetchQuestions(params: QuestionQuery) {
  return http.get<PageResult<QuestionItem>>('/questions', { params })
}

export function fetchQuestionDetail(id: number) {
  return http.get<QuestionDetail>(`/questions/${id}`)
}

export function createQuestion(payload: QuestionPayload) {
  return http.post<void>('/questions', payload)
}

export function updateQuestion(id: number, payload: QuestionPayload) {
  return http.put<void>(`/questions/${id}`, payload)
}

export function deleteQuestion(id: number) {
  return http.delete<void>(`/questions/${id}`)
}

/** 审核：pass=true 通过→已上架；pass=false 不通过→已驳回（rejectReason 必填）。 */
export function auditQuestion(id: number, payload: { pass: boolean; rejectReason?: string }) {
  return http.post<void>(`/questions/${id}/audit`, payload)
}

/** action=on 上架/重新上架（→待审核）；action=off 下架。 */
export function updateQuestionStatus(id: number, action: 'on' | 'off') {
  return http.post<void>(`/questions/${id}/status`, { action })
}

export function resubmitQuestion(id: number) {
  return http.post<void>(`/questions/${id}/resubmit`)
}

export function batchQuestionStatus(ids: number[], action: 'on' | 'off') {
  return http.post<void>('/questions/batch-status', { ids, action })
}

export function batchDeleteQuestions(ids: number[]) {
  return http.post<void>('/questions/batch-delete', { ids })
}

export function previewQuestionImport(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<QuestionImportPreview>('/questions/import/preview', formData)
}

export function confirmQuestionImport(token: string) {
  return http.post<QuestionImportConfirmResult>('/questions/import/confirm', { token })
}

export function downloadQuestionTemplate() {
  return downloadFile('/questions/import/template', {}, 'question_import_template.xlsx')
}

/** 按当前筛选导出（与导入 14 列一致、可回灌）。 */
export function exportQuestions(params: Omit<QuestionQuery, 'page' | 'pageSize'>) {
  return downloadFile('/questions/export', params as Record<string, unknown>, 'questions_export.xlsx')
}
