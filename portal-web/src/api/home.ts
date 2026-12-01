import { http } from './request'
import type { HotStage, LearningOverview, PlatformStats, WeekTrendItem } from '@/types/home'

/**
 * 首页接口（04 §4.2）。
 *
 * 学员端后端接口尚未建设，以下函数在请求失败时静默回退内置演示数据，
 * 保证首页完整可浏览；接口上线后自动切换真实数据，页面无需改动。
 * 演示数据仅用于开发期展示，不代表真实平台数据。
 *
 * P-H01/P-H02 为公开接口：401 不跳登录、失败不弹提示（后端过滤链尚未放行前会 401）；
 * P-H03 需登录：失败同样回退演示数据且不弹提示，但 401 仍按登录失效跳转登录页。
 */

const DEMO_PLATFORM_STATS: PlatformStats = {
  studentCount: 12580,
  questionCount: 1567,
  interviewCount: 3420,
  goodRate: 95
}

const DEMO_HOT_STAGES: HotStage[] = [
  { stageId: 1, subjectId: 1, subjectName: 'Java', stageName: 'Java 基础', questionCount: 128 },
  { stageId: 2, subjectId: 1, subjectName: 'Java', stageName: 'Java 集合框架', questionCount: 96 },
  { stageId: 3, subjectId: 2, subjectName: '前端', stageName: 'JavaScript 核心', questionCount: 112 },
  { stageId: 4, subjectId: 2, subjectName: '前端', stageName: 'Vue 框架', questionCount: 88 },
  { stageId: 5, subjectId: 3, subjectName: 'Python', stageName: 'Python 语法基础', questionCount: 76 },
  { stageId: 6, subjectId: 4, subjectName: '数据库', stageName: 'MySQL 进阶', questionCount: 104 },
  { stageId: 7, subjectId: 5, subjectName: 'Redis', stageName: 'Redis 核心', questionCount: 68 },
  { stageId: 8, subjectId: 6, subjectName: 'Spring', stageName: 'Spring Boot', questionCount: 92 }
]

/** 演示用近 7 天趋势：按当前日期动态生成，让柱状图看起来贴近真实使用。 */
function buildDemoWeekTrend(): WeekTrendItem[] {
  const counts = [18, 24, 12, 30, 21, 15, 12]
  return counts.map((count, index) => {
    const day = new Date()
    day.setDate(day.getDate() - (counts.length - 1 - index))
    const month = String(day.getMonth() + 1).padStart(2, '0')
    const date = String(day.getDate()).padStart(2, '0')
    return { date: `${day.getFullYear()}-${month}-${date}`, count }
  })
}

const DEMO_LEARNING_OVERVIEW = (): LearningOverview => {
  const weekTrend = buildDemoWeekTrend()
  return {
    learningStats: { consecutiveDays: 7, accuracyRate: 78, totalPracticeCount: 356 },
    weekTrend,
    todayCount: weekTrend[weekTrend.length - 1].count,
    guideFinished: false
  }
}

/** P-H01 平台数据（公开） */
export async function getPlatformStats(): Promise<PlatformStats> {
  try {
    return await http.get<PlatformStats>('/home/platform-stats', { skipAuthRedirect: true, silentError: true })
  } catch {
    return DEMO_PLATFORM_STATS
  }
}

/** P-H02 热门阶段（公开） */
export async function getHotStages(): Promise<HotStage[]> {
  try {
    return await http.get<HotStage[]>('/home/hot-stages', { skipAuthRedirect: true, silentError: true })
  } catch {
    return DEMO_HOT_STAGES
  }
}

/** P-H03 学习概览（需登录） */
export async function getLearningOverview(): Promise<LearningOverview> {
  try {
    return await http.get<LearningOverview>('/home/learning-overview', { silentError: true })
  } catch {
    return DEMO_LEARNING_OVERVIEW()
  }
}
