import { http } from './request'
import type { PracticeStartResult } from '@/types/question'
import type { WrongQuestionPage, WrongStats } from '@/types/wrong'

/** P-W01 错题统计（含高频错题 Top3） */
export function getWrongStats() {
  return http.get<WrongStats>('/wrong-questions/stats')
}

/** P-W02 错题分页列表 */
export function listWrongQuestions(params: {
  status?: number
  type?: number
  days?: number
  sort?: 'recent' | 'count'
  page?: number
  pageSize?: number
}) {
  return http.get<WrongQuestionPage>('/wrong-questions', { params })
}

/** P-W03 错题重做组卷（ids 为空 = 全部待复习） */
export function startWrongRedo(ids: number[]) {
  return http.post<PracticeStartResult>('/wrong-questions/redo-start', { ids })
}

/** P-W04 标记已掌握 */
export function markWrongMastered(wrongId: number) {
  return http.post<void>(`/wrong-questions/${wrongId}/mastered`)
}

/** P-W05 移除错题 */
export function removeWrong(wrongId: number) {
  return http.delete<void>(`/wrong-questions/${wrongId}`)
}
