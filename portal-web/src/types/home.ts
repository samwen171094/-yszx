/** 首页数据契约（04 §4.2 P-H01 ~ P-H03）。 */

/** P-H01 平台数据（公开）：Hero 首屏 4 项数字。 */
export interface PlatformStats {
  /** 注册学员数 */
  studentCount: number
  /** 精选面试题数 */
  questionCount: number
  /** AI 面试次数 */
  interviewCount: number
  /** 好评率（0-100 整数口径：历史 AI 面试 overallScore>=8 占比，D4-3 查询时聚合） */
  goodRate: number
}

/** P-H02 热门阶段（公开）：按题目数倒序 Top N。 */
export interface HotStage {
  stageId: number
  subjectId: number
  subjectName: string
  stageName: string
  questionCount: number
}

/** 近 7 天练习趋势的单日数据。 */
export interface WeekTrendItem {
  /** 日期 YYYY-MM-DD */
  date: string
  count: number
}

/** P-H03 学习概览（登录）：首页「继续学习」区块。 */
export interface LearningOverview {
  learningStats: {
    consecutiveDays: number
    accuracyRate: number
    totalPracticeCount: number
  }
  weekTrend: WeekTrendItem[]
  todayCount: number
  guideFinished: boolean
}
