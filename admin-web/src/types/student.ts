/** 学员管理（A-U01~A-U08）类型。时间为 UTC ISO 字符串，展示层转 Asia/Shanghai。 */

export interface StudentListItem {
  id: number
  nickname: string
  avatar: string | null
  mobile: string
  createdAt: string
  lastLoginAt: string | null
  status: number
  studyDays: number
  practiceCount: number
  interviewCount: number
}

export interface StudentDetail {
  id: number
  nickname: string
  avatar: string | null
  mobile: string
  email: string | null
  gender: number
  createdAt: string
  lastLoginAt: string | null
  status: number
  studyDays: number
  courseCount: number
  practiceCount: number
  accuracyRate: number
  interviewCount: number
}

export interface StudentInterviewRecord {
  id: number
  completedAt: string
  subjectName: string
  difficulty: number
  questionCount: number
  overallScore: number | null
}
