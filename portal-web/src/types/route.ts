/** 学员端学习路线契约（04 §4.6 P-R01 ~ P-R03，D4-24 口径）。 */

/** 路线摘要（学科节点内 routes[] 项） */
export interface RouteBrief {
  id: number
  name: string
  targetEducation: string | null
  description: string | null
  courseCount: number
  completedCourseCount: number
  /** 0~100 整数百分比 */
  progress: number
  /** 最近一次标记完成时间；无学习记录为 null */
  lastCompletedAt: string | null
}

/** P-R01 学科节点（学科卡片数据源） */
export interface RouteSubject {
  subjectId: number
  subjectName: string
  subjectIcon: string
  /** 启用路线数量（卡片展示「M 条路线」） */
  routeCount: number
  /** 以下三项字段保留但前端不渲染（R11④） */
  courseCount: number
  completedCourseCount: number
  progress: number
  routes: RouteBrief[]
}

/** P-R02 路线课程项（列表顺序即学习顺序） */
export interface RouteCourseItem {
  routeCourseId: number
  courseId: number
  name: string
  bvid: string | null
  durationMinutes: number | null
  source: number | null
  coverUrl: string | null
  completed: boolean
  sortOrder: number
}

/** P-R02 路线详情 */
export interface RouteDetail {
  id: number
  name: string
  subjectId: number
  targetEducation: string | null
  description: string | null
  courses: RouteCourseItem[]
}

/** P-R03 标记完成后的路线进度 */
export interface RouteProgress {
  courseCount: number
  completedCourseCount: number
  progress: number
}
