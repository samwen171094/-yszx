package com.yunshu.zhixue.modules.route.dto;

import java.time.LocalDateTime;

/**
 * 路线摘要（P-R01 学科节点内 routes[] 项）。
 *
 * @param id                   路线 ID
 * @param name                 路线名称
 * @param targetEducation      适合学历（可空）
 * @param description          路线描述（可空）
 * @param courseCount          该路线课程数
 * @param completedCourseCount 已完成课程数
 * @param progress             进度（0~100 整数百分比）
 * @param lastCompletedAt      该学员最近一次标记完成的时间（无学习记录为 null）
 */
public record PortalRouteBrief(
        Long id,
        String name,
        String targetEducation,
        String description,
        int courseCount,
        int completedCourseCount,
        int progress,
        LocalDateTime lastCompletedAt
) {
}
