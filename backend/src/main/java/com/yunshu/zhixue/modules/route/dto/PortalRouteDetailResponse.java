package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/**
 * P-R02 路线详情。
 *
 * @param id              路线 ID
 * @param name            路线名称
 * @param subjectId       学科 ID
 * @param targetEducation 适合学历（可空）
 * @param description     路线描述（可空）
 * @param courses         有序课程列表（sortOrder 升序）
 */
public record PortalRouteDetailResponse(
        Long id,
        String name,
        Long subjectId,
        String targetEducation,
        String description,
        List<PortalRouteCourseItem> courses
) {
}
