/** 学员端错题本契约（04 §4.5 P-W01 ~ P-W05）。 */

/** P-W01 错题统计 */
export interface WrongStats {
  total: number
  toReviewCount: number
  masteredCount: number
  /** 0~100 整数百分比 */
  masteryRate: number
  top3: { questionId: number; content: string; errorCount: number }[]
}

/** P-W02 错题列表项 */
export interface WrongQuestionItem {
  /** 错题记录 ID（标记已掌握 / 移除用） */
  id: number
  questionId: number
  type: number
  content: string
  options: { key: string; text: string }[]
  /** 组装字段：单选=正确项标识 / 多选=标识集合 / 判断·简答=原文 */
  correctAnswer: string | null
  /** 最近一次错误作答快照 */
  userAnswer: string | null
  analysis: string | null
  errorCount: number
  /** 连续纠正次数（达 3 自动已掌握） */
  correctedCount: number
  /** 1 待复习 / 2 已掌握 */
  status: number
  lastWrongAt: string | null
  /** 所属学科 / 分类（展示字段） */
  subjectName: string | null
  stageName: string | null
}

export interface WrongQuestionPage {
  list: WrongQuestionItem[]
  total: number
  page: number
  pageSize: number
}
