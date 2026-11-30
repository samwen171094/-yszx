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

export interface RouteCoursePreview {
  courseId: number
  name: string
  bvid: string | null
  durationMinutes: number | null
}

export interface RouteCourseDetail extends RouteCoursePreview {
  sortOrder: number
}

export interface RouteItem {
  id: number
  name: string
  icon: string | null
  subjectId: number
  subjectName: string
  subjectIcon: string | null
  targetEducation: string | null
  description: string | null
  status: number
  statusLabel: string
  courseCount: number
  totalDurationMinutes: number
  coursePreview: RouteCoursePreview[]
}

export interface RouteDetail extends RouteItem {
  courses: RouteCourseDetail[]
}

export interface RoutePayload {
  name: string
  subjectId: number
  targetEducation?: string | null
  icon?: string | null
  description?: string | null
  status?: number
}

export interface RouteCourseCandidateItem {
  courseId: number
  name: string
  bvid: string | null
  durationMinutes: number | null
  added: boolean
}

export interface RouteCourseCandidateGroup {
  subjectId: number | null
  subjectName: string
  mainSubject: boolean
  courses: RouteCourseCandidateItem[]
}

export interface RouteCourseCandidates {
  routeId: number
  groups: RouteCourseCandidateGroup[]
}

export interface RouteCoursesAddResult {
  addedCount: number
  skippedCount: number
}

// ---------- 题库管理 ----------

export interface StageDictItem {
  id: number
  name: string
}

export interface StageDictGroup {
  subjectId: number
  subjectName: string
  stages: StageDictItem[]
}

export interface QuestionStats {
  total: number
  onShelfCount: number
  pendingCount: number
  singleChoiceCount: number
  multipleChoiceCount: number
  judgeCount: number
  shortAnswerCount: number
  stages: StageDictGroup[]
}

export interface QuestionItem {
  id: number
  content: string
  stageId: number
  stageName: string
  subjectId: number | null
  subjectName: string
  type: number
  difficulty: number
  status: number
  createdAt: string
}

export interface QuestionOptionItem {
  optionKey: string
  optionText: string
  isCorrect: boolean
}

export interface QuestionDetail {
  id: number
  stageId: number
  stageName: string
  subjectId: number | null
  subjectName: string
  type: number
  difficulty: number
  content: string
  options: QuestionOptionItem[]
  answer: string | null
  analysis: string | null
  tags: string | null
  status: number
  rejectReason: string | null
  createdAt: string
  doneCount: number
  correctCount: number
  accuracyRate: number
}

export interface QuestionOptionPayload {
  optionText: string
  isCorrect: boolean
}

export interface QuestionPayload {
  stageId: number
  type: number
  difficulty: number
  content: string
  options?: QuestionOptionPayload[]
  answer?: string | null
  analysis?: string | null
  tags?: string | null
}

export interface QuestionImportWarning {
  row: number
  reason: string
}

export interface QuestionImportPreview {
  token: string
  fileName: string
  totalRows: number
  validCount: number
  warningCount: number
  warnings: QuestionImportWarning[]
  truncated: boolean
}

export interface QuestionImportConfirmResult {
  totalCount: number
}

// ---------- 面试题库 ----------

export interface InterviewQuestionItem {
  id: number
  subjectId: number
  subjectName: string
  content: string
  topic: string | null
  difficulty: number
  sourceType: number
  sourceDocName: string | null
  sourceSeq: number | null
  createdAt: string
}

export interface InterviewQuestionDetail {
  id: number
  subjectId: number
  subjectName: string
  content: string
  referenceAnswer: string | null
  topic: string | null
  difficulty: number
  tags: string | null
  sourceType: number
  sourceDocName: string | null
  sourceSeq: number | null
  createdAt: string
}

export interface InterviewQuestionPayload {
  subjectId: number
  content: string
  referenceAnswer?: string | null
  topic?: string | null
  difficulty?: number
  tags?: string | null
}

export interface InterviewImportSubjectSummary {
  subjectId: number
  subjectName: string
  count: number
}

export interface InterviewImportWarning {
  row: number
  reason: string
}

export interface InterviewImportRow {
  row: number
  subjectName: string
  content: string
  topic: string | null
  difficulty: number
  tags: string | null
}

export interface InterviewImportPreview {
  fileName: string
  fileSize: number
  totalCount: number
  subjectSummary: InterviewImportSubjectSummary[]
  warningCount: number
  warnings: InterviewImportWarning[]
  rows: InterviewImportRow[]
  truncated: boolean
  previewToken: string
}

export interface InterviewImportConfirmResult {
  totalCount: number
}
