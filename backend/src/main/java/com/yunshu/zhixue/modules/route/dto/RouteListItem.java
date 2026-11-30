package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/**
 * 路线卡片项（A-R01），A-R06 在此基础上追加 courses。
 */
public record RouteListItem(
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
        List<RouteCoursePreviewItem> coursePreview
) {
}
