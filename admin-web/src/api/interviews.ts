import { http } from './request'
import { downloadFile } from '@/utils/download'
import type { PageResult } from '@/types/api'
import type {
  InterviewImportConfirmResult,
  InterviewImportPreview,
  InterviewQuestionDetail,
  InterviewQuestionItem,
  InterviewQuestionPayload
} from '@/types/content'

export interface InterviewQuery {
  keyword?: string
  subjectId?: number
  topic?: string
  difficulty?: number
  unclassified?: boolean
  page: number
  pageSize: number
}

export function fetchInterviewQuestions(params: InterviewQuery) {
  return http.get<PageResult<InterviewQuestionItem>>('/interview-questions', { params })
}

export function fetchInterviewQuestion(id: number) {
  return http.get<InterviewQuestionDetail>(`/interview-questions/${id}`)
}

export function createInterviewQuestion(payload: InterviewQuestionPayload) {
  return http.post<void>('/interview-questions', payload)
}

/** 全字段覆盖（D4-19）：编辑须回填全部字段，未填即清空；来源三字段不变。 */
export function updateInterviewQuestion(id: number, payload: InterviewQuestionPayload) {
  return http.put<void>(`/interview-questions/${id}`, payload)
}

export function deleteInterviewQuestion(id: number) {
  return http.delete<void>(`/interview-questions/${id}`)
}

export function previewInterviewImport(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<InterviewImportPreview>('/interview-questions/import/preview', formData)
}

export function confirmInterviewImport(previewToken: string) {
  return http.post<InterviewImportConfirmResult>('/interview-questions/import/confirm', { previewToken })
}

export function downloadInterviewTemplate() {
  return downloadFile(
    '/interview-questions/import/template',
    {},
    'interview_question_import_template.xlsx'
  )
}
