import { http } from './request'
import type { RouteDetail, RouteProgress, RouteSubject } from '@/types/route'

/** P-R01 学科与路线列表（需登录；全量返回、不分页） */
export function getRouteSubjects() {
  return http.get<RouteSubject[]>('/routes')
}

/** P-R02 路线详情（有序课程 + 完成状态） */
export function getRouteDetail(routeId: number) {
  return http.get<RouteDetail>(`/routes/${routeId}`)
}

/** P-R03 标记课程完成（幂等、不可取消），返回该路线最新进度 */
export function markRouteCourseComplete(routeCourseId: number, courseId: number) {
  return http.post<RouteProgress>(`/route-courses/${routeCourseId}/complete`, { courseId })
}
