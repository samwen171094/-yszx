import { http } from './request'

export interface DashboardOverview {
  subjectCount: number
  questionCount: number
  studentCount: number
  interviewCount: number
  subjectTrend: string
  questionTrend: string
  studentTrend: string
  interviewTrend: string
}

export interface GrowthPoint {
  date: string
  count: number
}

export interface DistributionItem {
  subjectName: string
  count: number
}

export interface ActivityItem {
  username: string
  action: string
  detail: string | null
  time: string | null
}

export interface ActivityPage {
  list: ActivityItem[]
  total: number
  page: number
  pageSize: number
}

/** A-D01 统计卡与趋势（5min 缓存） */
export function getDashboardOverview() {
  return http.get<DashboardOverview>('/dashboard/overview')
}

/** A-D02 用户增长曲线 */
export function getUserGrowth(range: 7 | 30 | 90) {
  return http.get<GrowthPoint[]>('/dashboard/user-growth', { params: { range } })
}

/** A-D03 题目学科分布 */
export function getQuestionDistribution() {
  return http.get<DistributionItem[]>('/dashboard/question-distribution')
}

/** A-D04 最近活动 */
export function getRecentActivities(page = 1, pageSize = 8) {
  return http.get<ActivityPage>('/dashboard/recent-activities', { params: { page, pageSize } })
}
