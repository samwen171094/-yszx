package com.yunshu.zhixue.modules.route.dto;

/**
 * 路线详情课程行（A-R06 扁平有序数组，序号由前端按下标生成）。
 */
public record RouteCourseDetailItem(
        Long courseId,
        String name,
        String bvid,
        Integer durationMinutes,
        Integer sortOrder
) {
}
