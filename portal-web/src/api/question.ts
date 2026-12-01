import { http } from './request'
import type {
  QuestionBrowseDetail,
  QuestionBrowseItem,
  StageBrowseItem,
  SubjectBrowseItem
} from '@/types/question'

export interface QuestionPage {
  list: QuestionBrowseItem[]
  total: number
  page: number
  pageSize: number
}

/** P-B01 学科列表（公开） */
export function listSubjects() {
  return http.get<SubjectBrowseItem[]>('/subjects')
}

/** P-B02 阶段列表（公开） */
export function listStages(subjectId: number) {
  return http.get<StageBrowseItem[]>(`/subjects/${subjectId}/stages`)
}

/** P-B03 题目分页列表（公开浏览） */
export function listQuestions(params: {
  subjectId?: number
  stageId?: number
  type?: number
  difficulty?: number
  keyword?: string
  page?: number
  pageSize?: number
}) {
  return http.get<QuestionPage>('/questions', { params })
}

/**
 * P-B04 题目详情。
 * includeAnswer=true 请求答案与解析（需登录，未登录后端返回 10001）。
 */
export function getQuestionDetail(id: number, includeAnswer = false) {
  return http.get<QuestionBrowseDetail>(`/questions/${id}`, {
    params: { includeAnswer: includeAnswer ? 1 : 0 },
    // 游客查看解析时前端自行引导登录，不触发全局 401 跳转
    skipAuthRedirect: true,
    silentError: true
  })
}
