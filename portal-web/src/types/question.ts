/** 学员端题库浏览与刷题契约（04 §4.3 / §4.4）。 */

/** 题型：1 单选 / 2 多选 / 3 判断 / 4 简答 */
export type QuestionType = 1 | 2 | 3 | 4
/** 难度：1 简单 / 2 中等 / 3 困难 */
export type QuestionDifficulty = 1 | 2 | 3

/** P-B01 学科 */
export interface SubjectBrowseItem {
  id: number
  name: string
  description: string | null
  stageCount: number
  sortOrder: number
}

/** P-B02 阶段（questionCount 为已上架题目数） */
export interface StageBrowseItem {
  id: number
  name: string
  questionCount: number
  sortOrder: number
}

/** P-B03 题目列表项（不含选项/答案/解析） */
export interface QuestionBrowseItem {
  id: number
  type: QuestionType
  difficulty: QuestionDifficulty
  content: string
  subjectName: string | null
  stageName: string | null
  tags: string | null
  doneCount: number
  /** 整数百分比；无作答为 null */
  accuracyRate: number | null
}

/** P-B04 题目详情（未登录时 answer/analysis/inWrongBook 为 null） */
export interface QuestionBrowseDetail {
  id: number
  type: QuestionType
  difficulty: QuestionDifficulty
  content: string
  options: { key: string; text: string }[]
  tags: string | null
  subjectName: string | null
  stageName: string | null
  answer: string | null
  analysis: string | null
  inWrongBook: boolean | null
}

/** P-P01 练习题卡（不含答案与解析） */
export interface PracticeQuestion {
  id: number
  type: QuestionType
  difficulty: QuestionDifficulty
  content: string
  /** 判断题为空数组，前端按「正确 / 错误」渲染 */
  options: { key: string; text: string }[]
}

/** P-P01 响应 */
export interface PracticeStartResult {
  practiceId: string
  title: string
  questions: PracticeQuestion[]
}

/** P-P02 单题判分结果 */
export interface PracticeResultItem {
  questionId: number
  type: QuestionType
  isCorrect: boolean
  /** 客观题 10/0，简答为批改得分 */
  score: number
  /** 正确答案展示值 */
  answer: string
  analysis: string | null
  aiFeedback?: {
    score: number
    feedback: string
    keyPoints: string[]
    reference: string
  }
  /** 仅简答可能为 true（降级关键词判分） */
  degraded?: boolean
}

/** P-P02 响应 */
export interface PracticeSubmitResult {
  results: PracticeResultItem[]
}
