package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/**
 * P-R01 学科节点（学科卡片网格数据源）。
 *
 * @param subjectId            学科 ID
 * @param subjectName          学科名称
 * @param subjectIcon          学科图标（subject.icon）
 * @param routeCount           启用路线数量（卡片展示「M 条路线」，D4-24）
 * @param courseCount          学科级课程数（跨路线去重，前端不渲染，R11④）
 * @param completedCourseCount 学科级已完成数（跨路线去重，前端不渲染）
 * @param progress             学科级进度（前端不渲染）
 * @param routes               启用路线列表（lastCompletedAt 倒序 → id 升序）
 */
public record PortalRouteSubjectItem(
        Long subjectId,
        String subjectName,
        String subjectIcon,
        int routeCount,
        int courseCount,
        int completedCourseCount,
        int progress,
        List<PortalRouteBrief> routes
) {
}
