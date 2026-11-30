import { http } from './request'
import type {
  RouteCourseCandidates,
  RouteCoursePreview,
  RouteCoursesAddResult,
  RouteDetail,
  RouteItem,
  RoutePayload,
  SubjectOption
} from '@/types/content'

export function fetchRoutes() {
  return http.get<RouteItem[]>('/routes')
}

export function createRoute(payload: RoutePayload) {
  return http.post<{ id: number }>('/routes', payload)
}

export function updateRoute(id: number, payload: RoutePayload) {
  return http.put<void>(`/routes/${id}`, payload)
}

export function updateRouteStatus(id: number, status: number) {
  return http.put<void>(`/routes/${id}/status`, { status })
}

export function deleteRoute(id: number) {
  return http.delete<void>(`/routes/${id}`)
}

export function fetchRouteDetail(id: number) {
  return http.get<RouteDetail>(`/routes/${id}/detail`)
}

export function addRouteCourses(id: number, courseIds: number[]) {
  return http.post<RouteCoursesAddResult>(`/routes/${id}/courses`, { courseIds })
}

export function removeRouteCourse(id: number, courseId: number) {
  return http.delete<void>(`/routes/${id}/courses/${courseId}`)
}

export function sortRouteCourses(id: number, courseIds: number[]) {
  return http.put<void>(`/routes/${id}/courses/sort`, { courseIds })
}

export function fetchRouteSubjectOptions() {
  return http.get<SubjectOption[]>('/routes/subject-options')
}

/** 「从课程库添加」候选课程（详情页），按本学科/其他学科分组。 */
export function fetchRouteCourseCandidates(id: number, keyword?: string) {
  return http.get<RouteCourseCandidates>(`/routes/${id}/course-candidates`, {
    params: keyword ? { keyword } : {}
  })
}

/** 学科课程清单（新建/编辑弹窗勾选数据源）。 */
export function fetchSubjectCourses(subjectId: number, keyword?: string) {
  return http.get<RouteCoursePreview[]>('/routes/course-candidates', {
    params: keyword ? { subjectId, keyword } : { subjectId }
  })
}
