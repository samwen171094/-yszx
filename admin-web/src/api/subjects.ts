import { http } from './request'
import type {
  SortPayload,
  StagePayload,
  SubjectItem,
  SubjectPayload,
  SubjectStats
} from '@/types/content'

export function fetchSubjectStats() {
  return http.get<SubjectStats>('/subjects/stats')
}

export function fetchSubjects() {
  return http.get<SubjectItem[]>('/subjects')
}

export function createSubject(payload: SubjectPayload) {
  return http.post<void>('/subjects', payload)
}

export function updateSubject(id: number, payload: SubjectPayload) {
  return http.put<void>(`/subjects/${id}`, payload)
}

export function sortSubject(payload: SortPayload) {
  return http.put<void>('/subjects/sort', payload)
}

export function deleteSubject(id: number) {
  return http.delete<void>(`/subjects/${id}`)
}

export function createStage(subjectId: number, payload: StagePayload) {
  return http.post<void>(`/subjects/${subjectId}/stages`, payload)
}

export function updateStage(subjectId: number, id: number, payload: StagePayload) {
  return http.put<void>(`/subjects/${subjectId}/stages/${id}`, payload)
}

export function sortStage(subjectId: number, payload: SortPayload) {
  return http.put<void>(`/subjects/${subjectId}/stages/sort`, payload)
}

export function updateStageStatus(subjectId: number, id: number, status: number) {
  return http.put<void>(`/subjects/${subjectId}/stages/${id}/status`, { status })
}

export function deleteStage(subjectId: number, id: number) {
  return http.delete<void>(`/subjects/${subjectId}/stages/${id}`)
}
