export interface SubjectStats {
  totalSubjects: number
  subjectsWithStages: number
  totalStages: number
  totalQuestions: number
}

export interface StageItem {
  id: number
  name: string
  icon: string | null
  sortOrder: number
  status: number
  questionCount: number
}

export interface SubjectItem {
  id: number
  name: string
  icon: string
  description: string
  themeColor: string
  sortOrder: number
  courseCount: number
  routeCount: number
  questionCount: number
  stages: StageItem[]
}

export interface SubjectPayload {
  name: string
  icon: string
  description: string
  themeColor: string
  sortOrder: number
}

export interface StagePayload {
  name: string
  icon?: string | null
  sortOrder?: number | null
}

export interface SortPayload {
  id: number
  move: 'up' | 'down'
}

export interface SubjectOption {
  id: number
  name: string
}

export interface CourseStats {
  totalCourses: number
  totalHours: number
  relatedSubjectCount: number
  subjects: SubjectOption[]
}

export interface CourseItem {
  id: number
  name: string
  coverUrl: string | null
  durationMinutes: number
  source: number
  link: string | null
  bvid: string | null
  subjectId: number | null
  sortOrder: number | null
  subjectIds: number[]
  subjectNames: string[]
}

export interface CoursePayload {
  name: string
  coverUrl?: string | null
  durationMinutes: number
  source: number
  link?: string | null
  bvid?: string | null
  subjectId: number | null
  subjectIds: number[]
}

export interface CourseImportPreviewRow {
  row: number
  name: string
  status: string
  reason: string | null
  durationMinutes: number
  subjectNames: string[]
  bvid: string | null
  source: number
}

export interface CourseImportPreview {
  token: string
  fileName: string
  totalRows: number
  createCount: number
  updateCount: number
  warningCount: number
  referencedCourseCount: number
  referencedRouteCount: number
  truncated: boolean
  rows: CourseImportPreviewRow[]
}

export interface CourseImportConfirmResult {
  createCount: number
  updateCount: number
  totalCount: number
}
