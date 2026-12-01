package com.yunshu.zhixue.modules.route.dto;

/**
 * 路线课程项（P-R02，列表顺序即学习顺序）。
 *
 * @param routeCourseId   路线课程关联 ID（P-R03 标记完成用）
 * @param courseId        课程 ID
 * @param name            课程名称
 * @param bvid            B 站 BV 号（可空）
 * @param durationMinutes 时长（分钟，可空）
 * @param source          课程来源
 * @param coverUrl        封面直链（可空）
 * @param completed       该学员是否已学完
 * @param sortOrder       学习顺序
 */
public record PortalRouteCourseItem(
        Long routeCourseId,
        Long courseId,
        String name,
        String bvid,
        Integer durationMinutes,
        Integer source,
        String coverUrl,
        boolean completed,
        int sortOrder
) {
}
