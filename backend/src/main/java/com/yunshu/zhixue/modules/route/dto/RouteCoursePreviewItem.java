package com.yunshu.zhixue.modules.route.dto;

/**
 * 路线课程精简项：卡片「课程预览」与 A-R12 学科课程清单共用。
 */
public record RouteCoursePreviewItem(
        Long courseId,
        String name,
        String bvid,
        Integer durationMinutes
) {
}
