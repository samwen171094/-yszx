package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/**
 * 路线详情（A-R06）：卡片全字段 + 扁平有序课程数组。
 */
public record RouteDetailResponse(
        Long id,
        String name,
        String icon,
        Long subjectId,
        String subjectName,
        String subjectIcon,
        String targetEducation,
        String description,
        Integer status,
        String statusLabel,
        Long courseCount,
        Integer totalDurationMinutes,
        List<RouteCoursePreviewItem> coursePreview,
        List<RouteCourseDetailItem> courses
) {
}
