package com.yunshu.zhixue.modules.route.dto;

/**
 * 路线进度（P-R03 响应，供前端同步刷新路线 Tab 与路线头部两处进度）。
 *
 * @param courseCount          路线课程数
 * @param completedCourseCount 已完成课程数
 * @param progress             进度（0~100 整数百分比）
 */
public record PortalRouteProgressResponse(int courseCount, int completedCourseCount, int progress) {
}
