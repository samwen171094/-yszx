/** 学员端 AI 面试契约（04 §4.7 P-I01 ~ P-I08）。 */

/** P-I01 面试配置 */
export interface InterviewConfig {
  subjects: { subjectId: number; subjectName: string }[]
  difficulties: number[]
  questionCountOptions: number[]
  defaultCount: number
  /** 今日剩余 AI 面试次数（每日 5 次） */
  remainingCount: number
  timeoutMinutes: number
}

/** P-I02 发起面试响应 */
export interface InterviewStartResult {
  sessionId: string
  questions: {
    order: number
    subjectId: number
    difficulty: number
    content: string
    /** bank 题库 / ai 快照题 */
    source: string
  }[]
  questionCount: number
}

/** P-I03 逐题评分事件 */
export interface GradeEvent {
  order: number
  score: number
  feedback: string
  degraded: boolean
  referencePoints: string[]
}

/** P-I04 结束面试响应 */
export interface InterviewFinishResult {
  reportId: number | null
  overallScore: number
}

/** P-I05 报告详情 */
export interface InterviewReport {
  overallScore: number
  /** 相比上次（无上一条为 null） */
  trendDelta: number | null
  dimensions: Record<string, number>
  strengths: string[]
  weaknesses: { problem: string; advice: string }[]
  suggestions: string[]
  improveCards: { type: string; content: string }[]
  questionReviews: {
    order: number
    questionText: string
    studentAnswer: string | null
    score: number
    feedback: string | null
    answered: boolean
  }[]
  /** AI 快照题占比（0~100） */
  aiCoverage: number
  recordId: number
  subjectId: number
  subjectName: string
  difficulty: number
  completedAt: string | null
}

/** P-I07 记录列表项 */
export interface InterviewRecordItem {
  recordId: number
  subjectId: number
  subjectName: string | null
  difficulty: number
  questionCount: number
  overallScore: number | null
  totalDuration: number | null
  completedAt: string | null
  hasReport: boolean
}

/** P-I08 面试统计 */
export interface InterviewStats {
  interviewTotal: number
  avgScore: number
  maxScore: number
  totalDuration: number
}
