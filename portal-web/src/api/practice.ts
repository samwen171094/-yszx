import { http } from './request'
import type { PracticeStartResult, PracticeSubmitResult } from '@/types/question'

/** P-P01 开始练习（组卷不含答案；practiceId 由前端生成并原样回传） */
export function startPractice(payload: {
  source: 'question' | 'subject' | 'wrong_redo'
  questionId?: number
  subjectId?: number
  stageId?: number
  type?: number
  difficulty?: number
  count?: number
  mode?: number
  practiceId?: string
}) {
  return http.post<PracticeStartResult>('/practice/start', payload)
}

/** P-P02 提交作答（客观题代码判分 / 简答 AI 批改；answers 只含已作答题目） */
export function submitPractice(
  practiceId: string,
  payload: {
    answers: { questionId: number; answer: string; durationSeconds?: number }[]
    mode?: number
  }
) {
  return http.post<PracticeSubmitResult>(`/practice/${practiceId}/submit`, payload)
}
